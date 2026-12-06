package com.xreft.shapix

private val CROP_STRINGS: Map<Lang, Map<String, String>> = mapOf(
    Lang.Ar to mapOf(
        "manualCrop" to "قص يدوي",
        "cropHint" to "اسحب المقابض أو أضلاع الإطار لتحديد المنطقة، واسحب داخله لتحريكه",
        "applyBtn" to "تطبيق"
    ),
    Lang.Fa to mapOf(
        "manualCrop" to "برش دستی",
        "cropHint" to "دستگیره‌ها یا لبه‌های کادر را بکشید تا ناحیه مشخص شود؛ برای جابه‌جایی، داخل کادر را بکشید",
        "applyBtn" to "اعمال"
    ),
    Lang.En to mapOf(
        "manualCrop" to "Manual crop",
        "cropHint" to "Drag the handles or edges to select the area; drag inside to move it",
        "applyBtn" to "Apply"
    )
)

fun cropText(lang: Lang, key: String): String = CROP_STRINGS[lang]?.get(key) ?: key
