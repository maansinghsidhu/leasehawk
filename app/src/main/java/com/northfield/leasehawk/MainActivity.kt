package com.northfield.leasehawk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.leasehawk.ui.LeaseHawkApp
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: LeaseHawkViewModel
    private var pendingCaptureStateCode: String = "CA"
    private var pendingPickStateCode: String = "CA"

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importUriDocument(uri, pendingPickStateCode)
        }
    }

    private val cameraPreviewLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.importCameraBitmap(bitmap, pendingCaptureStateCode)
        }
    }

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) {
            pendingCaptureStateCode = savedInstanceState.getString(KEY_CAPTURE_STATE, "CA")
            pendingPickStateCode = savedInstanceState.getString(KEY_PICK_STATE, "CA")
        }

        val container = (application as LeaseHawkApplication).container
        viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LeaseHawkViewModel(
                        leaseRepository = container.leaseRepository,
                        preferencesRepository = container.preferencesRepository,
                        entitlementRepository = container.entitlementRepository,
                        aiRepository = container.aiRepository,
                        cloudSyncRepository = container.cloudSyncRepository,
                        documentExtractor = container.documentExtractor,
                        dossierExporter = container.dossierExporter,
                        onWidgetSyncRequested = { container.refreshWidgets() },
                    ) as T
                }
            },
        )[LeaseHawkViewModel::class.java]

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    container.entitlementRepository.refreshEntitlements()
                }
            },
        )

        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(uiState.pendingShareArtifact) {
                val artifact = uiState.pendingShareArtifact
                if (artifact != null) {
                    val shareIntent = container.dossierExporter.createShareIntent(
                        artifact = artifact,
                        subject = "LeaseHawk Audit — ${artifact.label}",
                    )
                    runCatching {
                        startActivity(Intent.createChooser(shareIntent, "Share LeaseHawk Dossier"))
                    }
                    viewModel.clearPendingShareArtifact()
                }
            }

            LeaseHawkApp(
                viewModel = viewModel,
                activity = this,
                onPickDocument = { stateCode ->
                    pendingPickStateCode = stateCode
                    openDocumentLauncher.launch(arrayOf("application/pdf", "image/*", "text/plain"))
                },
                onCapturePhoto = { stateCode ->
                    pendingCaptureStateCode = stateCode
                    val granted = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        cameraPreviewLauncher.launch(null)
                    } else {
                        requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CAPTURE_STATE, pendingCaptureStateCode)
        outState.putString(KEY_PICK_STATE, pendingPickStateCode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.getStringExtra("shortcut_action")) {
            "paste_text" -> viewModel.setScanSheetVisible(true)
            "sample_calculator" -> viewModel.loadSampleLease(0)
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val sharedUri = getParcelableUri(intent, Intent.EXTRA_STREAM)
                if (sharedUri != null) {
                    viewModel.importUriDocument(sharedUri, "CA")
                } else if (!sharedText.isNullOrBlank()) {
                    viewModel.analyzeAndSaveLease(
                        propertyName = "Shared Lease Snippet",
                        stateCode = "CA",
                        rawText = sharedText,
                        sourceType = "SHARE_TEXT",
                    )
                }
            }
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    viewModel.importUriDocument(uri, "CA")
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUri(intent: Intent, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }

    private companion object {
        const val KEY_CAPTURE_STATE = "pending_capture_state"
        const val KEY_PICK_STATE = "pending_pick_state"
    }
}
