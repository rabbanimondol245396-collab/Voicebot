package com.example.speech

data class VoicePersona(
    val id: String,
    val name: String,
    val description: String,
    val genderLabel: String,
    val pitch: Float,
    val speed: Float,
    val sampleText: String
)

object VoicePresets {
    val presets = listOf(
        VoicePersona(
            id = "female_gentle",
            name = "শান্ত ও মিষ্টি কণ্ঠ (মহিলা)",
            description = "কোমল, স্পষ্ট ও আন্তরিক স্বর—কৃষকদের সহজে বোঝার উপযোগী",
            genderLabel = "মহিলা কণ্ঠ",
            pitch = 1.15f,
            speed = 0.90f,
            sampleText = "আসসালামু আলাইকুম ভাই! রাব্বানী ট্রেডার্সে আপনাকে স্বাগতম। ধানের ব্লাস্ট বা আলুর নাবি ধসার জন্য আপনি যেকোনো ওষুধ নির্ভয়ে নিতে পারেন।"
        ),
        VoicePersona(
            id = "male_expert",
            name = "অভিজ্ঞ কৃষি কর্মকর্তা (পুরুষ)",
            description = "গম্ভীর, পেশাদার ও সুনির্দিষ্ট নির্দেশনামূলক কণ্ঠ",
            genderLabel = "পুরুষ কণ্ঠ",
            pitch = 0.85f,
            speed = 0.88f,
            sampleText = "আসসালামু আলাইকুম ভাই, ফসলে সঠিক মাত্রায় ওষুধ স্প্রে করুন। প্রতি লিটার পানিতে ১ মিলি হারে স্প্রে করলে ফলন ভালো পাবেন।"
        ),
        VoicePersona(
            id = "male_friendly",
            name = "প্রাণবন্ত দোকানী (পুরুষ)",
            description = "মিষ্টি, ঘরোয়া ও পরিচিত গ্রামীণ আন্তরিকতার সুর",
            genderLabel = "পুরুষ কণ্ঠ",
            pitch = 0.98f,
            speed = 0.94f,
            sampleText = "ভাই কেমন আছেন? এমিস্টার টপ এবং ভার্টিমেক আমাদের দোকানে পর্যাপ্ত পরিমাণে রয়েছে।"
        ),
        VoicePersona(
            id = "respectful_senior",
            name = "ধীরস্থির ও শ্রুতিমধুর (শ্রদ্ধাশীল)",
            description = "ধীর লয় ও প্রতিটি শব্দের নিখুঁত উচ্চারণ—বয়স্কদের উপযোগী",
            genderLabel = "ধীর লয়",
            pitch = 0.92f,
            speed = 0.82f,
            sampleText = "ভাই, ওষুধ স্প্রে করার আগে অবশ্যই মুখে গামছা বা মাস্ক বেঁধে নিবেন এবং বিকেলে স্প্রে করবেন।"
        ),
        VoicePersona(
            id = "female_energetic",
            name = "উজ্জ্বল ও সপ্রতিভ কণ্ঠ (মহিলা)",
            description = "উদ্যমী, স্পষ্ট ও দ্রুত তথ্য প্রদানকারী সুর",
            genderLabel = "মহিলা কণ্ঠ",
            pitch = 1.25f,
            speed = 0.95f,
            sampleText = "আসসালামু আলাইকুম! রাব্বানী ট্রেডার্সে আজকের সেরা কীটনাশকের দরদাম জেনে নিন।"
        )
    )
}
