package com.example.data

import com.example.model.KnowledgeEntry
import com.example.model.Product
import com.example.model.ProductSize

object PreloadedData {
    val initialProducts = listOf(
        Product(
            id = 1,
            name = "এমিস্টার টপ ৩২৫ এসসি",
            genericName = "Azoxystrobin 200g/L + Difenoconazole 125g/L",
            category = "ছত্রাকনাশক",
            sizes = listOf(
                ProductSize("৫০ মিলি", 240.0, 35),
                ProductSize("১০০ মিলি", 450.0, 50),
                ProductSize("২৫০ মিলি", 1050.0, 20),
                ProductSize("৫০০ মিলি", 1980.0, 10)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ১ মিলি হারে মিশিয়ে বিকেলে ভালো করে স্প্রে করুন। ধানের খোল পোড়া ও ব্লাস্ট রোগে ১৫ দিন পর দ্বিতীয় স্প্রে করুন।",
            targetPests = "ধানের ব্লাস্ট, খোল পোড়া, পাতা ঝলসানো, সবজির ডাল পচা ও মরিচের ডাই-ব্যাক",
            description = "সিনজেন্টা কোম্পানির শীর্ষ মানের প্রতিরোধক ও প্রতিকারক ছত্রাকনাশক। গাছকে সতেজ ও সবুজ রাখে।",
            barcode = "890123456001",
            syncId = "preset_prod_1"
        ),
        Product(
            id = 2,
            name = "ভার্টিমেক ০১৮ ইসি",
            genericName = "Abamectin 18g/L",
            category = "মাকড়নাশক ও কীটনাশক",
            sizes = listOf(
                ProductSize("৫০ মিলি", 190.0, 40),
                ProductSize("১০০ মিলি", 360.0, 25),
                ProductSize("২৫০ মিলি", 850.0, 15)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ১.২ মিলি মিশিয়ে পাতার নিচের অংশে স্প্রে করুন। তীব্র রোদ বা বৃষ্টির আগে স্প্রে করবেন না।",
            targetPests = "মরিচ ও বেগুনের লাল মাকড়, হলুদ মাকড়, থ্রিপস এবং লেদা পোকা",
            description = "গাছের পাতার ভেতর প্রবেশ করে লুকানো মাকড় দমন করে অত্যন্ত দ্রুত ও দীর্ঘস্থায়ী ফলাফল দেয়।",
            barcode = "890123456002",
            syncId = "preset_prod_2"
        ),
        Product(
            id = 3,
            name = "স্কোর ২৫০ ইসি",
            genericName = "Difenoconazole 250g/L",
            category = "ছত্রাকনাশক",
            sizes = listOf(
                ProductSize("৫০ মিলি", 210.0, 30),
                ProductSize("১০০ মিলি", 390.0, 45),
                ProductSize("২৫০ মিলি", 920.0, 18),
                ProductSize("৫০০ মিলি", 1750.0, 8)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ০.৫ মিলি হারে ভালো করে মিশিয়ে আক্রান্ত গাছে স্প্রে করুন।",
            targetPests = "সবজির আগাম ও নাবি ধসা, পাতা ঝলসানো, ফল পচা, মরিচের অ্যানথ্রাকনোজ ও দাগ রোগ",
            description = "গাছের অভ্যন্তরে দ্রুত ছড়িয়ে পড়ে ছড়ায় আক্রান্ত রোগ সমূলে বিনষ্ট করে।",
            barcode = "890123456003",
            syncId = "preset_prod_3"
        ),
        Product(
            id = 4,
            name = "অটোস্টিন ৫০ ডব্লিউডিপি",
            genericName = "Carbendazim 50% WP",
            category = "ছত্রাকনাশক",
            sizes = listOf(
                ProductSize("৫০ গ্রাম", 85.0, 60),
                ProductSize("১০০ গ্রাম", 160.0, 80),
                ProductSize("৫০০ গ্রাম", 750.0, 25),
                ProductSize("১ কেজি", 1450.0, 12)
            ),
            usageInstructions = "স্প্রে করার জন্য প্রতি লিটার পানিতে ২ গ্রাম। বীজ শোধনের জন্য প্রতি কেজি বীজে ২.৫ গ্রাম হারে মিশিয়ে ছায়ায় শুকিয়ে বপন করুন।",
            targetPests = "বীজবাহিত রোগ, গোড়া পচা, শিকড় পচা, উইল্ট বা ঢলে পড়া ও পাতার দাগ",
            description = "কৃষকদের সবচেয়ে বিশ্বস্ত বহুমুখী প্রতিরোধক ছত্রাকনাশক ও বীজ শোধক।",
            barcode = "890123456004",
            syncId = "preset_prod_4"
        ),
        Product(
            id = 5,
            name = "রিডোমিল গোল্ড ৬৮ ডব্লিউজি",
            genericName = "Mefenoxam 4% + Mancozeb 64%",
            category = "ছত্রাকনাশক",
            sizes = listOf(
                ProductSize("১০০ গ্রাম", 280.0, 50),
                ProductSize("২৫০ গ্রাম", 670.0, 30),
                ProductSize("৫০০ গ্রাম", 1300.0, 20),
                ProductSize("১ কেজি", 2500.0, 10)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ২ গ্রাম (বিঘায় ৪০০ গ্রাম) স্প্রে করুন। কুয়াশাচ্ছন্ন আবহাওয়ায় ৭ দিন অন্তর স্প্রে করলে নাবি ধসা হয় না।",
            targetPests = "আলু ও টমেটোর মারাত্মক নাবি ধসা (Late Blight) ও ডাউনি মিলডিউ",
            description = "আলু চাষীদের প্রাণ রক্ষাকারী স্পেশাল ওষুধ যা কুয়াশার তীব্র আক্রমণেও ফসল রক্ষা করে।",
            barcode = "890123456005",
            syncId = "preset_prod_5"
        ),
        Product(
            id = 6,
            name = "ভিটাভ্যাক্স ২০০ এফএফ",
            genericName = "Carboxin 200g/L + Thiram 200g/L",
            category = "ছত্রাকনাশক ও বীজ শোধক",
            sizes = listOf(
                ProductSize("৫০ মিলি", 110.0, 40),
                ProductSize("১০০ মিলি", 200.0, 55),
                ProductSize("২৫০ মিলি", 480.0, 20)
            ),
            usageInstructions = "প্রতি কেজি ধানের বীজে আড়াই মিলি ভিটাভ্যাক্স সামান্য পানিতে গুলে মেখে ছাঁয়ায় শুকিয়ে নিন।",
            targetPests = "বীজবাহিত ছত্রাক, চারা ধসা ও বাকানি রোগ",
            description = "ধান ও গমের বীজ শোধনে সর্বাধিক জনপ্রিয় ও কার্যকর বীজ শোধক।",
            barcode = "890123456006",
            syncId = "preset_prod_6"
        ),
        Product(
            id = 7,
            name = "কুপ্রোক্সাট ৩৫০ এসসি",
            genericName = "Tribasic Copper Sulfate 345g/L",
            category = "ব্যাকটেরিয়া ও ছত্রাকনাশক",
            sizes = listOf(
                ProductSize("১০০ মিলি", 180.0, 35),
                ProductSize("২৫০ মিলি", 420.0, 20),
                ProductSize("৫০০ মিলি", 800.0, 15)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ২ মিলি হারে মিশিয়ে গাছের পাতা ও কান্ডে স্প্রে করুন।",
            targetPests = "লেবুর ক্যাঙ্কার, ধানের ব্যাকটেরিয়াল লিফ ব্লাইট ও সবজির পচা রোগ",
            description = "তরল কপার ফর্মুলেশন যা সহজেই পানির সাথে মিশে যায় এবং নজেল জ্যাম হয় না।",
            barcode = "890123456007",
            syncId = "preset_prod_7"
        ),
        Product(
            id = 8,
            name = "নাইট্রো ৫০৫ ইসি",
            genericName = "Chlorpyrifos 50% + Cypermethrin 5%",
            category = "কীটনাশক",
            sizes = listOf(
                ProductSize("১০০ মিলি", 220.0, 50),
                ProductSize("২৫০ মিলি", 520.0, 30),
                ProductSize("৪০০ মিলি", 820.0, 15),
                ProductSize("১ লিটার", 1950.0, 8)
            ),
            usageInstructions = "প্রতি লিটার পানিতে ১.৫ থেকে ২ মিলি মিশিয়ে গাছে স্প্রে করুন। তীব্র গন্ধযুক্ত হওয়ায় পোকা দ্রুত মারা যায় ও পালায়।",
            targetPests = "ধানের মাজরা পোকা, পাতা মোড়ানো পোকা, গান্ধী পোকা ও ডগা ছিদ্রকারী",
            description = "দ্বৈত অ্যাকশন সম্পন্ন কীটনাশক যা স্পর্শক ও পাকস্থলী বিষক্রিয়ায় পোকা নিধন করে।",
            barcode = "890123456008",
            syncId = "preset_prod_8"
        )
    )

    val initialKnowledge = listOf(
        KnowledgeEntry(
            id = 1,
            topic = "ধানের ব্লাস্ট রোগ দমন",
            crop = "ধান",
            pestOrDisease = "ব্লাস্ট রোগ (পাতা ব্লাস্ট, গিট ব্লাস্ট, নেক ব্লাস্ট)",
            question = "ধানের ব্লাস্ট বা পাতা ঝলসানো রোগের লক্ষণ ও চিকিৎসা কী?",
            answer = "আসসালামু আলাইকুম ভাই। ধানের পাতা যদি চোখের আকৃতি বা ডিম্বাকৃতি ধূসর বাদামী দাগ হয়ে পুড়ে যায়, তবে তা ব্লাস্ট রোগ।\nচিকিৎসা:\n১. জমিতে ইউরিয়া সারের অতিরিক্ত প্রয়োগ বন্ধ রাখুন এবং পটাশ সার দিন।\n২. আমাদের দোকানের 'এমিস্টার টপ ৩২৫ এসসি' প্রতি লিটার পানিতে ১ মিলি হারে অথবা ট্রাইসাইক্লাজল গ্রুপের ট্রপার বিকেলে স্প্রে করুন।\n৩. জমির পানি ধরে রাখুন। ইনশাআল্লাহ ধানের ফসল নিরাপদ থাকবে।",
            keywords = listOf("ব্লাস্ট", "ধান", "পাতা পোড়া", "নেক ব্লাস্ট", "এমিস্টার টপ", "পাতা ঝলসানো"),
            syncId = "preset_know_1"
        ),
        KnowledgeEntry(
            id = 2,
            topic = "আলুর নাবি ধসা রোগ",
            crop = "আলু",
            pestOrDisease = "নাবি ধসা (Late Blight)",
            question = "কুয়াশায় আলুর গাছ পচে যাচ্ছে, কি ওষুধ দিতে হবে?",
            answer = "ভাই, কুয়াশা ও মেঘলা আবহাওয়ায় আলুর মারাত্মক নাবি ধসা রোগ দেখা দেয়। পাতার কিনারা জলছাপের মত পচে কালো হয়ে যায়।\nপ্রতিকার:\n১. কোনো বিলম্ব না করে 'রিডোমিল গোল্ড ৬৮ ডব্লিউজি' প্রতি লিটার পানিতে ২ গ্রাম হারে ভালো করে স্প্রে করুন।\n২. রোগ খুব বেশি হলে সিকিউর বা এক্রোব্যাট এম জেড দিতে পারেন।\n৩. কুয়াশা চলাকালীন ৭ থেকে ১০ দিন পরপর স্প্রে সতর্কতামূলকভাবে চালিয়ে যাবেন।",
            keywords = listOf("আলু", "নাবি ধসা", "লেট ব্লাইট", "রিডোমিল", "রিডোমিল গোল্ড", "পচা রোগ"),
            syncId = "preset_know_2"
        ),
        KnowledgeEntry(
            id = 3,
            topic = "বেগুনের ডগা ও ফল ছিদ্রকারী পোকা",
            crop = "বেগুন",
            pestOrDisease = "ডগা ও ফল ছিদ্রকারী পোকা",
            question = "বেগুনের ডগা শুকিয়ে নুয়ে পড়ে এবং বেগুনের ভেতর পোকা হয়, এর সমাধান কী?",
            answer = "আসসালামু আলাইকুম ভাই। এটি বেগুনের প্রধান শত্রু ডগা ও ফল ছিদ্রকারী লেদা পোকা।\nব্যবস্থাপনা:\n১. আক্রান্ত ডগা ও পোকাযুক্ত বেগুন ছিঁড়ে মাটির নিচে পুঁতে ফেলুন।\n২. জমিতে ফেরোমোন ফাঁদ ব্যবহার করুন।\n৩. স্প্রের জন্য আমাদের দোকান থেকে 'নাইট্রো ৫০৫ ইসি' প্রতি লিটারে ২ মিলি অথবা 'ভার্টিমেক' ১.৫ মিলি হারে ৫-৭ দিন পরপর বিকেলে স্প্রে করুন।",
            keywords = listOf("বেগুন", "ডগা ছিদ্রকারী", "ফল ছিদ্রকারী", "পোকা", "নাইট্রো", "ভার্টিমেক"),
            syncId = "preset_know_3"
        ),
        KnowledgeEntry(
            id = 4,
            topic = "মরিচের পাতা কোকড়ানো বা পাতা কুকড়ে যাওয়া",
            crop = "মরিচ",
            pestOrDisease = "মাকড় ও থ্রিপস পোকা",
            question = "মরিচ গাছের পাতা কোকড়া হয়ে যাচ্ছে এবং ফুল ঝরে যাচ্ছে, কি করব?",
            answer = "ভাই, মরিচের পাতা যদি নৌকার মতো নিচের দিকে কোঁকড়ায় তবে তা লাল মাকড়ের আক্রমণ; আর উপরের দিকে কোঁকড়ালে থ্রিপস বা সাদা মাছির কাজ।\nপ্রতিকার:\n১. লাল মাকড়ের জন্য 'ভার্টিমেক ০১৮ ইসি' প্রতি লিটার পানিতে ১.২ মিলি মিশিয়ে পাতার নিচে স্প্রে করুন।\n২. থ্রিপসের জন্য ইমিডাক্লোপ্রিড গ্রুপের এডমায়ার বা টিডো মিশিয়ে দিন। ২-৩ দিনের মধ্যে নতুন তাজা পাতা বের হবে।",
            keywords = listOf("মরিচ", "পাতা কোকড়ানো", "কুকড়ে যাওয়া", "মাকড়", "ভার্টিমেক", "থ্রিপস"),
            syncId = "preset_know_4"
        ),
        KnowledgeEntry(
            id = 5,
            topic = "ধানের মাজরা পোকা দমন",
            crop = "ধান",
            pestOrDisease = "হলুদ মাজরা পোকা (মরা ডিগ ও সাদা শীষ)",
            question = "ধানের গাছ কেটে দিচ্ছে এবং শীষ সাদা হয়ে শুকিয়ে যাচ্ছে, কি ঔষধ দিব?",
            answer = "ভাই, এটি মাজরা পোকার আক্রমণ। কুশি অবস্থায় হলে 'মরা ডিগ' এবং থোড় বের হওয়ার পর হলে 'সাদা শীষ' বা চিটা দেখা দেয়।\nব্যবস্থাপনা:\n১. জমিতে ডালপালা পুঁতে পার্চিং বা পাখি বসার ব্যবস্থা করুন যাতে পোকার মথ খেয়ে ফেলে।\n২. দানাদার প্রয়োগে: জমিতে ৩ ইঞ্চি পানি থাকা অবস্থায় প্রতি বিঘায় ভিরতাকো বা ডায়াজিনন ছিটিয়ে দিন।\n৩. স্প্রে করতে চাইলে: আমাদের 'নাইট্রো ৫০৫ ইসি' প্রতি লিটার পানিতে ২ মিলি হারে বিকেলে স্প্রে করুন।",
            keywords = listOf("মাজরা", "মাজরা পোকা", "সাদা শীষ", "মরা ডিগ", "নাইট্রো", "ধানের পোকা"),
            syncId = "preset_know_5"
        ),
        KnowledgeEntry(
            id = 6,
            topic = "কীটনাশক ব্যবহারের সঠিক নিরাপত্তা ও নিয়মাবলী",
            crop = "সকল ফসল",
            pestOrDisease = "নিরাপত্তা বিধি",
            question = "কীটনাশক স্প্রে করার সময় কৃষকদের কী কী সতর্কতা অবলম্বন করা উচিত?",
            answer = "সম্মানিত কৃষক ভাইয়েরা, কীটনাশক ব্যবহারের সময় অবশ্যই:\n১. মুখে মাস্ক বা গামছা বাঁধবেন এবং চোখে চশমা ও গায়ে ফুলহাতা জামা পরিধান করবেন।\n২. বাতাসের বিপরীত দিকে কখনোই স্প্রে করবেন না, বাতাসের অনুকূলে স্প্রে করুন।\n৩. স্প্রে করার সময় ধূমপান, পান বা খাবার খাবেন না।\n৪. স্প্রে শেষ করে ভালো করে সাবান দিয়ে গোসল করে পোশাক ধুয়ে ফেলবেন।\n৫. কীটনাশকের খালি বোতল মাটিতে গভীর গর্ত করে পুঁতে ফেলবেন।",
            keywords = listOf("ব্যবহার বিধি", "সতর্কতা", "নিয়ম", "নিরাপত্তা", "স্প্রে করার নিয়ম", "ডোজ"),
            syncId = "preset_know_6"
        )
    )

    val initialPronunciations = listOf(
        com.example.model.PronunciationCorrection(
            id = 1,
            misheardWord = "ভিটাবাক্স",
            correctProductName = "ভিটাভ্যাক্স ২০০ এফএফ",
            productId = 6,
            notes = "উচ্চারণে ব/ভ ও আকার বিকৃতি",
            syncId = "preset_pron_1"
        ),
        com.example.model.PronunciationCorrection(
            id = 2,
            misheardWord = "ভিটাবেক্স",
            correctProductName = "ভিটাভ্যাক্স ২০০ এফএফ",
            productId = 6,
            notes = "গ্রাম্য উচ্চারণ 'ভিটাবেক্স'",
            syncId = "preset_pron_2"
        ),
        com.example.model.PronunciationCorrection(
            id = 3,
            misheardWord = "এমিস্টার",
            correctProductName = "এমিস্টার টপ ৩২৫ এসসি",
            productId = 1,
            notes = "সংক্ষিপ্ত মৌখিক নাম",
            syncId = "preset_pron_3"
        ),
        com.example.model.PronunciationCorrection(
            id = 4,
            misheardWord = "এমিস্টর",
            correctProductName = "এমিস্টার টপ ৩২৫ এসসি",
            productId = 1,
            notes = "ও-কার বিশিষ্ট ভুল উচ্চারণ",
            syncId = "preset_pron_4"
        ),
        com.example.model.PronunciationCorrection(
            id = 5,
            misheardWord = "ভারতিমেক",
            correctProductName = "ভার্টিমেক ০১৮ ইসি",
            productId = 2,
            notes = "রেফ অস্পষ্ট উচ্চারণ 'ভারতিমেক'",
            syncId = "preset_pron_5"
        ),
        com.example.model.PronunciationCorrection(
            id = 6,
            misheardWord = "বার্টিমেক",
            correctProductName = "ভার্টিমেক ০১৮ ইসি",
            productId = 2,
            notes = "ভ এর স্থলে ব উচ্চারণ",
            syncId = "preset_pron_6"
        ),
        com.example.model.PronunciationCorrection(
            id = 7,
            misheardWord = "রেডোমিল",
            correctProductName = "রিডোমিল গোল্ড ৬৮ ডব্লিউজি",
            productId = 5,
            notes = "এ-কার বিশিষ্ট ভুল উচ্চারণ",
            syncId = "preset_pron_7"
        ),
        com.example.model.PronunciationCorrection(
            id = 8,
            misheardWord = "অটুস্টিন",
            correctProductName = "অটোস্টিন ৫০ ডব্লিউডিপি",
            productId = 4,
            notes = "উ-কার বিশিষ্ট ভুল উচ্চারণ",
            syncId = "preset_pron_8"
        ),
        com.example.model.PronunciationCorrection(
            id = 9,
            misheardWord = "কুপ্রক্সাট",
            correctProductName = "কুপ্রোক্সাট ৩৫০ এসসি",
            productId = 7,
            notes = "ও-কারহীন মুখের উচ্চারণ",
            syncId = "preset_pron_9"
        ),
        com.example.model.PronunciationCorrection(
            id = 10,
            misheardWord = "নাইত্রো",
            correctProductName = "নাইট্রো ৫০৫ ইসি",
            productId = 8,
            notes = "ত্ৰ ও ট্র এর আঞ্চলিক উচ্চারণ",
            syncId = "preset_pron_10"
        )
    )
}
