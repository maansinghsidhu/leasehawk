package com.northfield.leasehawk.data.sync

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.leasehawk.BuildConfig
import com.northfield.leasehawk.data.prefs.PreferencesRepository
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudAccountState(
    val isFirebaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

interface CloudSyncRepository {
    val accountState: StateFlow<CloudAccountState>
    fun refreshAuthState()
    suspend fun signInWithGoogle(activity: Activity)
    suspend fun signOut()
    suspend fun syncBundlesToCloud(bundles: List<LeaseAnalysisBundle>): Result<Int>
}

class FirebaseCloudSyncRepository(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
) : CloudSyncRepository {

    private val _accountState = MutableStateFlow(CloudAccountState())
    override val accountState: StateFlow<CloudAccountState> = _accountState.asStateFlow()

    private fun isFirebaseReady(): Boolean {
        return runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }

    private fun getTenantAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance().apply {
            setTenantId(BuildConfig.FIREBASE_TENANT_ID)
        }
    }

    private fun getNamedFirestore(): FirebaseFirestore {
        return FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            BuildConfig.FIRESTORE_DATABASE_ID,
        )
    }

    override fun refreshAuthState() {
        val ready = isFirebaseReady()
        if (!ready) {
            _accountState.update {
                it.copy(
                    isFirebaseConfigured = false,
                    isSignedIn = false,
                    statusMessage = "Offline-only mode active (cloud sync activates with Play Firebase config).",
                )
            }
            return
        }
        val user = runCatching { getTenantAuth().currentUser }.getOrNull()
        _accountState.update {
            it.copy(
                isFirebaseConfigured = true,
                isSignedIn = user != null,
                userEmail = user?.email,
                userDisplayName = user?.displayName,
            )
        }
    }

    override suspend fun signInWithGoogle(activity: Activity) {
        if (!isFirebaseReady()) {
            _accountState.update {
                it.copy(statusMessage = "Cloud sync unavailable in local preview build without google-services.json.")
            }
            return
        }

        val webClientResId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        if (webClientResId == 0) {
            _accountState.update {
                it.copy(
                    statusMessage = "Google OAuth web client ID not configured yet; local Room backup remains active.",
                )
            }
            return
        }

        val serverClientId = context.getString(webClientResId)
        _accountState.update { it.copy(isSyncing = true, statusMessage = "Opening Google sign-in...") }

        runCatching {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            getTenantAuth().signInWithCredential(firebaseCred).await()
        }.onSuccess { authResult ->
            val user = authResult.user
            _accountState.update {
                it.copy(
                    isFirebaseConfigured = true,
                    isSignedIn = user != null,
                    userEmail = user?.email,
                    userDisplayName = user?.displayName,
                    isSyncing = false,
                    statusMessage = "Signed in as ${user?.email ?: "Tenant Account"}.",
                )
            }
        }.onFailure { err ->
            _accountState.update {
                it.copy(
                    isSyncing = false,
                    statusMessage = "Sign-in cancelled or unavailable: ${err.localizedMessage ?: "Unknown error"}",
                )
            }
        }
    }

    override suspend fun signOut() {
        if (isFirebaseReady()) {
            runCatching { getTenantAuth().signOut() }
        }
        _accountState.update {
            it.copy(
                isSignedIn = false,
                userEmail = null,
                userDisplayName = null,
                statusMessage = "Signed out. All leases stay safely on-device.",
            )
        }
    }

    override suspend fun syncBundlesToCloud(bundles: List<LeaseAnalysisBundle>): Result<Int> {
        return withContext(Dispatchers.IO) {
            if (!isFirebaseReady()) {
                return@withContext Result.failure(
                    IllegalStateException("Cloud backend unprovisioned in this build."),
                )
            }
            val uid = runCatching { getTenantAuth().currentUser?.uid }.getOrNull()
                ?: return@withContext Result.failure(
                    IllegalStateException("Sign in with Google first to sync to cloud."),
                )

            _accountState.update {
                it.copy(isSyncing = true, statusMessage = "Syncing ${bundles.size} lease folio(s)...")
            }

            return@withContext runCatching {
                val db = getNamedFirestore()
                val userDoc = db.collection("users").document(uid)
                val now = System.currentTimeMillis()

                bundles.forEach { bundle ->
                    val leaseData = mapOf(
                        "id" to bundle.document.id,
                        "propertyName" to bundle.document.propertyName,
                        "stateCode" to bundle.document.stateCode,
                        "baseRentCents" to bundle.document.baseRentCents,
                        "effectiveMonthlyCostCents" to bundle.summary.effectiveMonthlyCostCents,
                        "leaseRiskIndex" to bundle.summary.leaseRiskIndex,
                        "leaseEndIso" to bundle.document.leaseEndIso,
                        "noticeDeadlineIso" to bundle.summary.noticeDeadlineIso,
                        "updatedAtEpochMs" to bundle.document.updatedAtEpochMs,
                    )
                    userDoc.collection("records")
                        .document("leases")
                        .collection("items")
                        .document(bundle.document.id)
                        .set(leaseData, SetOptions.merge())
                        .await()

                    bundle.clauses.forEach { clause ->
                        val clauseData = mapOf(
                            "id" to clause.id,
                            "leaseId" to clause.leaseId,
                            "title" to clause.title,
                            "severity" to clause.severity.name,
                            "userMarginNote" to clause.userMarginNote,
                            "isBookmarked" to clause.isBookmarked,
                        )
                        userDoc.collection("records")
                            .document("lease_clauses")
                            .collection("items")
                            .document(clause.id)
                            .set(clauseData, SetOptions.merge())
                            .await()
                    }
                }

                userDoc.collection("preferences")
                    .document("client")
                    .set(mapOf("lastSyncedAtEpochMs" to now), SetOptions.merge())
                    .await()

                preferencesRepository.setLastSyncEpoch(now)
                _accountState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = "Synced ${bundles.size} lease folio(s) to encrypted cloud.",
                    )
                }
                bundles.size
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = "Sync failed: ${err.localizedMessage ?: "Check connection"}",
                    )
                }
            }
        }
    }
}
