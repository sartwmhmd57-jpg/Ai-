package com.example.data

enum class AspectMode(
    val labelAr: String,
    val ratioLabel: String,
    val fastWidth: Int,
    val fastHeight: Int,
    val hdWidth: Int,
    val hdHeight: Int
) {
    PORTRAIT_9_16(
        labelAr = "ريلز / شورتس",
        ratioLabel = "9:16",
        fastWidth = 540,
        fastHeight = 960,
        hdWidth = 720,
        hdHeight = 1280
    ),
    LANDSCAPE_16_9(
        labelAr = "يوتيوب عريض",
        ratioLabel = "16:9",
        fastWidth = 960,
        fastHeight = 540,
        hdWidth = 1280,
        hdHeight = 720
    )
}

enum class ExportQuality(val labelAr: String, val fps: Int, val bitrate: Int) {
    FAST_M8(labelAr = "سريع (مثالي لـ Tab M8)", fps = 18, bitrate = 1_800_000),
    HD_720P(labelAr = "جودة HD 720p", fps = 24, bitrate = 3_200_000)
}

enum class MotionStyle(val labelAr: String) {
    ZOOM_IN("تقريب سينمائي"),
    ZOOM_OUT("إبعاد واسع"),
    PAN_LEFT("تحريك لليسار"),
    PAN_RIGHT("تحريك لليمين");

    companion object {
        fun fromKey(key: String): MotionStyle =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: ZOOM_IN
    }
}

enum class ChannelCategory(val labelAr: String, val samplePrompt: String) {
    MYSTERY("أسرار وغموض", "لغز اختفاء سفينة ماري سيليست خلف المشهد"),
    SCIENCE("حقائق علمية", "كيف يعمل الثقب الأسود وماذا يحدث خلف الأفق"),
    HISTORY("قصص تاريخية", "القصة الحقيقية خلف بناء مكتبة الإسكندرية القديمة"),
    TECH("خلف كواليس التقنية", "كيف بدأت فكرة الذكاء الاصطناعي من غرفة صغيرة"),
    CINEMA("كواليس السينما", "أسرار الخدع البصرية في أفلام هوليوود الشهيرة")
}

data class GeneratedSceneDraft(
    val title: String,
    val narration: String,
    val caption: String,
    val imagePrompt: String,
    val motionStyle: MotionStyle,
    val durationSeconds: Int
)

data class AiVideoPlan(
    val title: String,
    val hook: String,
    val researchSummary: String,
    val hashtags: String,
    val scenes: List<GeneratedSceneDraft>
)

data class ExportProgress(
    val stageLabel: String,
    val progress: Float
)

data class VideoProjectWithScenes(
    val project: ProjectEntity,
    val scenes: List<SceneEntity>
)
