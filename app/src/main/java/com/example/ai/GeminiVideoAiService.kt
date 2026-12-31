package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AiVideoPlan
import com.example.data.AspectMode
import com.example.data.ChannelCategory
import com.example.data.GeneratedSceneDraft
import com.example.data.MotionStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiVideoAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface AiResult<out T> {
    data class Success<T>(val data: T) : AiResult<T>
    data class Error(val messageAr: String, val isQuotaOrBilling: Boolean = false) : AiResult<Nothing>
}

class GeminiVideoAiService {

    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy Arabic title for the video"),
            "hook" to Schema.string(description = "Strong Arabic opening hook sentence (first 3 seconds)"),
            "researchSummary" to Schema.string(description = "Concise Arabic summary of factual research behind the topic"),
            "hashtags" to Schema.string(description = "Space-separated Arabic hashtags including #خلف_مشهد"),
            "scenes" to Schema.array(
                description = "Ordered list of video scenes",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short 2-4 word Arabic scene title"),
                        "narration" to Schema.string(description = "Engaging Arabic voiceover script for this scene (15-28 words)"),
                        "caption" to Schema.string(description = "Short punchy Arabic subtitle caption displayed on screen (max 9 words)"),
                        "imagePrompt" to Schema.string(description = "Detailed cinematic English prompt for generating a photorealistic visual frame, no text, no watermark"),
                        "motionStyle" to Schema.enumeration(
                            values = listOf("ZOOM_IN", "ZOOM_OUT", "PAN_LEFT", "PAN_RIGHT"),
                            description = "Camera motion effect for the scene"
                        ),
                        "durationSeconds" to Schema.integer(description = "Estimated scene duration in seconds (between 4 and 9)")
                    )
                )
            )
        )
    )

    private val systemPrompt = content {
        text(
            "أنت مخرج وباحث محترف لقناة يوتيوب وشورتس عربية باسم \"خلف مشهد\". " +
                "مهمتك تقديم محتوى موثوق مبني على البحث والحقائق بأسلوب قصصي مشوق وسريع الإيقاع. " +
                "اكتب النصوص الصوتية باللغة العربية الفصحى المبسطة والطبيعية والمناسبة للتعليق الصوتي. " +
                "اجعل وصف الصور imagePrompt باللغة الإنجليزية فقط وبأسلوب سينمائي واقعي عالي الجودة بدون أي نصوص داخل الصورة."
        )
    }

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = videoPlanSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy {
        createPlanModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createPlanModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun createImageModel(aspectMode: AspectMode): GenerativeModel {
        val ratio = when (aspectMode) {
            AspectMode.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
            AspectMode.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val portraitImageModel by lazy { createImageModel(AspectMode.PORTRAIT_9_16) }
    private val landscapeImageModel by lazy { createImageModel(AspectMode.LANDSCAPE_16_9) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateVideoPlan(
        topic: String,
        category: ChannelCategory,
        sceneCount: Int,
        aspectMode: AspectMode
    ): AiResult<AiVideoPlan> {
        val orientationHint = if (aspectMode == AspectMode.PORTRAIT_9_16) {
            "فيديو عمودي قصير (Shorts/Reels 9:16)"
        } else {
            "فيديو يوتيوب عرضي (16:9)"
        }
        val prompt = buildString {
            appendLine("قم بالبحث المعرفي وبناء خطة فيديو كاملة لقناة \"خلف مشهد\".")
            appendLine("الموضوع: $topic")
            appendLine("التصنيف: ${category.labelAr}")
            appendLine("نوع الفيديو: $orientationHint")
            appendLine("عدد المشاهد المطلوب: ${sceneCount.coerceIn(3, 6)} مشاهد مرتبة درامياً (خطاف مشوق، حقائق خلف المشهد، خاتمة قوية تدعو للمتابعة).")
            appendLine("احرص على أن تكون المعلومات دقيقة وموثوقة، وكل imagePrompt يصف مشهداً سينمائياً مختلفاً وغنياً بصرياً.")
        }

        return try {
            val jsonString = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return AiResult.Error("أرجع النموذج استجابة فارغة. حاول مرة أخرى.")
            }

            val parsed = parsePlanJson(jsonString)
            AiResult.Success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Video plan generation timed out", e)
            AiResult.Error("انتهت مهلة البحث وإنشاء المشاهد. تأكد من الاتصال وحاول مجدداً.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video plan generation failed", e)
            AiResult.Error(friendlyErrorMessage(e))
        }
    }

    suspend fun generateSceneImage(
        imagePrompt: String,
        aspectMode: AspectMode
    ): AiResult<Bitmap> {
        val model = if (aspectMode == AspectMode.PORTRAIT_9_16) {
            portraitImageModel
        } else {
            landscapeImageModel
        }
        val enrichedPrompt =
            "$imagePrompt, cinematic documentary film still, moody studio lighting, dramatic depth of field, high detail, clean frame, no text, no subtitles, no watermark"

        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = model.generateContent(enrichedPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap != null) {
                AiResult.Success(bitmap)
            } else {
                AiResult.Error("لم يرجع النموذج صورة لهذا الوصف. جرّب تعديل الوصف أو اختر صورة من الجهاز.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            AiResult.Error("استغرق توليد الصورة أكثر من 60 ثانية. يمكنك المحاولة مجدداً أو اختيار صورة من الجهاز.")
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            AiResult.Error(
                messageAr = "تم تجاوز حصة توليد الصور. يرجى الترقية أو استخدام صور من الجهاز مؤقتاً.",
                isQuotaOrBilling = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            val raw = e.localizedMessage.orEmpty()
            val isBillingOrQuota = raw.contains("billing", ignoreCase = true) ||
                raw.contains("blaze", ignoreCase = true) ||
                raw.contains("quota", ignoreCase = true) ||
                raw.contains("429")
            AiResult.Error(
                messageAr = if (isBillingOrQuota) {
                    "توليد الصور بالذكاء الاصطناعي يتطلب خطة Firebase Blaze أو تجاوز الحد المسموح حالياً. يمكنك رفع صورك مباشرة من الجهاز بالضغط على \"صورة من الجهاز\".\n($raw)"
                } else {
                    friendlyErrorMessage(e)
                },
                isQuotaOrBilling = isBillingOrQuota
            )
        }
    }

    private fun parsePlanJson(jsonString: String): AiVideoPlan {
        val obj = JSONObject(jsonString)
        val scenesArray = obj.getJSONArray("scenes")
        val scenes = (0 until scenesArray.length()).map { i ->
            val s = scenesArray.getJSONObject(i)
            GeneratedSceneDraft(
                title = s.optString("title", "مشهد ${i + 1}"),
                narration = s.optString("narration", ""),
                caption = s.optString("caption", ""),
                imagePrompt = s.optString("imagePrompt", "cinematic documentary dark studio lighting"),
                motionStyle = MotionStyle.fromKey(s.optString("motionStyle", "ZOOM_IN")),
                durationSeconds = s.optInt("durationSeconds", 6).coerceIn(4, 10)
            )
        }
        return AiVideoPlan(
            title = obj.optString("title", "فيديو جديد - خلف مشهد"),
            hook = obj.optString("hook", ""),
            researchSummary = obj.optString("researchSummary", ""),
            hashtags = obj.optString("hashtags", "#خلف_مشهد"),
            scenes = scenes
        )
    }

    private fun friendlyErrorMessage(e: Exception): String {
        val msg = e.localizedMessage.orEmpty()
        return when {
            msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                "تعذر التحقق من خدمة Firebase App Check (403). تأكد من تشغيل التطبيق بالنسخة المفعّلة."
            msg.contains("network", ignoreCase = true) || msg.contains("Unable to resolve", ignoreCase = true) ->
                "لا يوجد اتصال بالإنترنت. يمكنك تعديل المشاهد وتصدير الصور المحفوظة محلياً."
            msg.isNotBlank() -> msg
            else -> "حدث خطأ غير متوقع أثناء الاتصال بالذكاء الاصطناعي."
        }
    }
}
