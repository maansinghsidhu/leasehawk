package com.northfield.leasehawk.data.ai

import android.content.Context
import android.graphics.BitmapFactory
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.northfield.leasehawk.domain.AiAuditResult
import com.northfield.leasehawk.domain.AiRedFlagItem
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

interface LeaseAiRepository {
    suspend fun runClauseAudit(
        bundle: LeaseAnalysisBundle,
        pageImagesJpeg: List<ByteArray> = emptyList(),
    ): AiAuditResult
}

class FirebaseLeaseAiRepository(private val context: Context) : LeaseAiRepository {

    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    override suspend fun runClauseAudit(
        bundle: LeaseAnalysisBundle,
        pageImagesJpeg: List<ByteArray>,
    ): AiAuditResult = withContext(Dispatchers.IO) {
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) {
            return@withContext deterministicFallbackAudit(bundle)
        }

        val liveAttempt = runCatching {
            val schema = Schema.obj(
                properties = mapOf(
                    "summaryVerdict" to Schema.string(
                        "Concise 2-sentence audit verdict of tenant risk and fee inflation.",
                    ),
                    "overallRiskScore" to Schema.integer("Risk score 0-100."),
                    "detectedJunkFeeTotalMonthlyUsd" to Schema.double(
                        "Total monthly hidden/mandatory add-on fees in USD.",
                    ),
                    "redFlags" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "clauseTitle" to Schema.string("Short clause heading"),
                                "severity" to Schema.string("CRITICAL, WARNING, or INFO"),
                                "hiddenFeeMonthlyUsd" to Schema.double("Estimated monthly cost in USD"),
                                "explanation" to Schema.string("Plain-English tenant impact"),
                                "landlordRepairShift" to Schema.boolean(
                                    "True if clause shifts landlord repair duties",
                                ),
                                "politeCounterOfferRedline" to Schema.string(
                                    "Ready-to-send polite landlord redline",
                                ),
                            ),
                        ),
                    ),
                    "landlordNegotiationEmail" to Schema.string(
                        "Polite, firm email requesting the top redlines before signing.",
                    ),
                ),
            )

            val model = Firebase.ai(
                app = FirebaseApp.getInstance(),
                backend = GenerativeBackend.googleAI(),
            ).generativeModel(
                modelName = "gemini-2.5-flash",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                },
            )

            val promptText = buildString {
                appendLine("You are LeaseHawk, a tenant lease auditor.")
                appendLine("Property: ${bundle.document.propertyName}")
                appendLine("State Jurisdiction: ${bundle.stateRule.stateName} (${bundle.stateRule.statuteSummary})")
                appendLine("Base Rent: ${LeaseImportSanitizer.formatDollars(bundle.summary.baseRentCents)}/mo")
                appendLine("Deposit: ${LeaseImportSanitizer.formatDollars(bundle.document.securityDepositCents)}")
                appendLine(
                    "Analyze this residential lease for predatory clauses, hidden junk fees, " +
                        "repair liability shifts, and provide polite counter-offer redlines:",
                )
                appendLine(bundle.document.rawText.take(18_000))
            }

            val response = withTimeout(8_000L) {
                model.generateContent(
                    content {
                        pageImagesJpeg.take(3).forEach { jpeg ->
                            val bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
                            if (bitmap != null) {
                                image(bitmap)
                            }
                        }
                        text(promptText)
                    },
                )
            }

            val rawJson = response.text?.trim().orEmpty()
            require(rawJson.isNotEmpty()) { "Empty AI response" }
            jsonCodec.decodeFromString(AiAuditResult.serializer(), rawJson).copy(generatedByLiveModel = true)
        }

        liveAttempt.getOrElse {
            deterministicFallbackAudit(bundle)
        }
    }

    companion object {
        fun deterministicFallbackAudit(bundle: LeaseAnalysisBundle): AiAuditResult {
            val feeUsd = bundle.summary.hiddenFeeMonthlyDeltaCents / 100.0
            val flags = bundle.clauses.map { clause ->
                AiRedFlagItem(
                    clauseTitle = clause.title,
                    severity = clause.severity.name,
                    hiddenFeeMonthlyUsd = clause.estimatedMonthlyImpactCents / 100.0,
                    explanation = clause.plainEnglishSummary,
                    landlordRepairShift = clause.category.name == "REPAIR_SHIFT",
                    politeCounterOfferRedline = clause.suggestedRedline.ifBlank {
                        "Request mutual written amendment clarifying fair allocation before lease execution."
                    },
                )
            }
            val topRedlines = flags.take(3).joinToString("\n") {
                "- ${it.clauseTitle}: ${it.politeCounterOfferRedline}"
            }
            val email = buildString {
                appendLine("Subject: Lease Review & Requested Clarifications - ${bundle.document.propertyName}")
                appendLine()
                appendLine("Hello Leasing Team,")
                appendLine(
                    "Thank you for sending the lease for ${bundle.document.propertyName}. " +
                        "I am excited to move forward and would appreciate addressing ${flags.size} items " +
                        "so the agreement aligns with ${bundle.stateRule.stateName} standards:",
                )
                appendLine(topRedlines)
                appendLine()
                appendLine(
                    "Please let me know if you can issue an updated addendum reflecting these adjustments " +
                        "so I can sign promptly.",
                )
                appendLine("Best regards,")
            }
            val effRent = LeaseImportSanitizer.formatDollars(bundle.summary.effectiveMonthlyCostCents)
            val verdict = "True effective rent is $effRent/mo (+${bundle.summary.hiddenFeePremiumPct}% " +
                "above base rent) with a Risk Index of ${bundle.summary.leaseRiskIndex}/100 under " +
                "${bundle.stateRule.stateName} guidelines."
            return AiAuditResult(
                summaryVerdict = verdict,
                overallRiskScore = bundle.summary.leaseRiskIndex,
                detectedJunkFeeTotalMonthlyUsd = feeUsd,
                redFlags = flags,
                landlordNegotiationEmail = email,
                generatedByLiveModel = false,
            )
        }
    }
}
