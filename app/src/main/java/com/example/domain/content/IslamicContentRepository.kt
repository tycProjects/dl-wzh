package com.example.domain.content

import com.example.domain.model.AllahNameItem
import com.example.domain.model.DhikrItem
import com.example.domain.model.DuaItem
import com.example.domain.model.HadithItem
import com.example.domain.model.QuranAyah
import com.example.domain.model.QuranSurahSection

/**
 * Verified offline Islamic content repository containing authentic Hadiths, Duas,
 * Morning/Evening Azkar (Hisn al-Muslim), Quran Surahs, and the 99 Names of Allah
 * in Arabic, English, and Bangla.
 */
object IslamicContentRepository {

    val hadiths: List<HadithItem> = listOf(
        HadithItem(
            id = "h1",
            arabic = "بَشِّرِ الْمَشَّائِينَ فِي الظُّلَمِ إِلَى الْمَسَاجِدِ بِالنُّورِ التَّامِّ يَوْمَ الْقِيَامَةِ",
            english = "Give glad tidings to those who walk to the mosques in the darkness of complete light on the Day of Resurrection.",
            bangla = "রাতের অন্ধকারে যারা মসজিদের দিকে হেঁটে যায়, তাদেরকে কিয়ামতের দিন পরিপূর্ণ নূরের সুসংবাদ দাও।",
            source = "Sunan Abi Dawud 561, Jami' at-Tirmidhi 223",
            narrator = "Buraydah al-Aslami (RA)"
        ),
        HadithItem(
            id = "h2",
            arabic = "رَكْعَتَا الْفَجْرِ خَيْرٌ مِنَ الدُّنْيَا وَمَا فِيهَا",
            english = "The two rak'ahs of Fajr (Sunnah) are better than the world and everything in it.",
            bangla = "ফজরের দুই রাকাত সুন্নত নামাজ দুনিয়া এবং এর মধ্যে যা কিছু আছে তার চেয়েও উত্তম।",
            source = "Sahih Muslim 725a",
            narrator = "Aishah (RA)"
        ),
        HadithItem(
            id = "h3",
            arabic = "مَنْ صَلَّى الْبَرْدَيْنِ دَخَلَ الْجَنَّةَ",
            english = "Whoever prays the two cool prayers (Fajr and Asr) will enter Paradise.",
            bangla = "যে ব্যক্তি দুই শীতল সময়ের নামাজ (ফজর ও আসর) আদায় করবে, সে জান্নাতে প্রবেশ করবে।",
            source = "Sahih al-Bukhari 574",
            narrator = "Abu Musa al-Ash'ari (RA)"
        ),
        HadithItem(
            id = "h4",
            arabic = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى",
            english = "Actions are judged by intentions, and every person shall have what they intended.",
            bangla = "সমস্ত আমল নিয়তের ওপর নির্ভরশীল এবং প্রত্যেক ব্যক্তি তাই পাবে যা সে নিয়ত করবে।",
            source = "Sahih al-Bukhari 1, Sahih Muslim 1907",
            narrator = "Umar ibn al-Khattab (RA)"
        ),
        HadithItem(
            id = "h5",
            arabic = "أَحَبُّ الأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ",
            english = "The most beloved deeds to Allah are those that are most consistent, even if they are small.",
            bangla = "আল্লাহর নিকট সর্বাধিক প্রিয় আমল হলো যা নিয়মিত করা হয়, যদিও তা পরিমাণে কম হয়।",
            source = "Sahih al-Bukhari 6464",
            narrator = "Aishah (RA)"
        ),
        HadithItem(
            id = "h6",
            arabic = "خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ",
            english = "The best among you are those who learn the Quran and teach it.",
            bangla = "তোমাদের মধ্যে সর্বোত্তম সেই ব্যক্তি যে নিজে কুরআন শেখে এবং অন্যকে শেখায়।",
            source = "Sahih al-Bukhari 5027",
            narrator = "Uthman ibn Affan (RA)"
        ),
        HadithItem(
            id = "h7",
            arabic = "مَنْ صَلَّى الصُّبْحَ فَهُوَ فِي ذِمَّةِ اللَّهِ",
            english = "Whoever prays the Fajr prayer is under the protection of Allah.",
            bangla = "যে ব্যক্তি ফজরের নামাজ আদায় করে, সে আল্লাহর জিম্মায় (নিরাপত্তায়) থাকে।",
            source = "Sahih Muslim 657a",
            narrator = "Jundub ibn Abdullah (RA)"
        )
    )

    val duas: List<DuaItem> = listOf(
        DuaItem(
            id = "d1",
            titleEn = "Waking Up for Fajr",
            titleBn = "ঘুম থেকে জাগ্রত হওয়ার দোয়া",
            titleAr = "دعاء الاستيقاظ من النوم",
            arabic = "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ",
            transliteration = "Alhamdu lillahil-ladhi ahyana ba'da ma amatana wa ilayhin-nushur",
            english = "All praise is for Allah who gave us life after having taken it from us, and unto Him is the resurrection.",
            bangla = "সমস্ত প্রশংসা সেই আল্লাহর জন্য যিনি আমাদেরকে মৃত্যুর (ঘুমের) পর পুনরায় জীবিত করেছেন এবং তাঁরই দিকে প্রত্যাবর্তন।",
            reference = "Sahih al-Bukhari 6312"
        ),
        DuaItem(
            id = "d2",
            titleEn = "After Hearing the Adhan",
            titleBn = "আযান শোনার পরের দোয়া",
            titleAr = "الدعاء بعد الأذان",
            arabic = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ وَالصَّلَاةِ الْقَائِمَةِ آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ",
            transliteration = "Allahumma Rabba hadhihid-da'watit-tammah was-salatil-qa'imah, ati Muhammadanil-wasilata wal-fadilah, wab'ath-hu maqaman mahmudanil-ladhi wa'adtah",
            english = "O Allah, Lord of this perfect call and established prayer, grant Muhammad the intercession and favor, and raise him to the praised station You have promised him.",
            bangla = "হে আল্লাহ! এই পরিপূর্ণ আহ্বান ও প্রতিষ্ঠিত সালাতের রব, মুহাম্মাদ (সা.)-কে ওসীলা ও মর্যাদা দান করুন এবং তাঁকে মাকামে মাহমুদে পৌঁছিয়ে দিন যার প্রতিশ্রুতি আপনি তাঁকে দিয়েছেন।",
            reference = "Sahih al-Bukhari 614"
        ),
        DuaItem(
            id = "d3",
            titleEn = "Master Supplication for Forgiveness (Sayyidul Istighfar)",
            titleBn = "সাইয়্যিদুল ইস্তেগফার",
            titleAr = "سيد الاستغفار",
            arabic = "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ خَلَقْتَنِي وَأَنَا عَبْدُكَ وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ",
            transliteration = "Allahumma Anta Rabbi la ilaha illa Anta, khalaqtani wa ana 'abduka, wa ana 'ala 'ahdika wa wa'dika mastata'tu, a'udhu bika min sharri ma sana'tu, abu'u laka bini'matika 'alayya wa abu'u bidhanbi, faghfir li fa innahu la yaghfirudh-dhunuba illa Anta",
            english = "O Allah, You are my Lord, none has the right to be worshipped except You. You created me and I am Your servant, and I abide to Your covenant and promise as best I can. I seek refuge in You from the evil of what I have done. I acknowledge Your favor upon me and I acknowledge my sin, so forgive me, for verily none can forgive sins except You.",
            bangla = "হে আল্লাহ! আপনি আমার রব, আপনি ছাড়া কোনো ইলাহ নেই। আপনি আমাকে সৃষ্টি করেছেন এবং আমি আপনার বান্দা। আমি সাধ্যমতো আপনার অঙ্গীকারের ওপর আছি। আমার কৃতকর্মের অনিষ্ট থেকে আপনার আশ্রয় চাই। আমার ওপর আপনার নেয়ামত এবং আমার গুনাহ স্বীকার করছি; অতএব আমাকে ক্ষমা করুন, কারণ আপনি ছাড়া গুনাহ ক্ষমা করার আর কেউ নেই।",
            reference = "Sahih al-Bukhari 6306"
        ),
        DuaItem(
            id = "d4",
            titleEn = "Seeking Beneficial Knowledge & Provision",
            titleBn = "উপকারী জ্ঞান ও হালাল রিযিকের দোয়া",
            titleAr = "دعاء طلب العلم النافع والرزق الطيب",
            arabic = "اللَّهُمَّ إِنِّي أَسْأَلُكَ عِلْمًا نَافِعًا وَرِزْقًا طَيِّبًا وَعَمَلًا مُتَقَبَّلًا",
            transliteration = "Allahumma inni as'aluka 'ilman nafi'an wa rizqan tayyiban wa 'amalan mutaqabbalan",
            english = "O Allah, indeed I ask You for beneficial knowledge, pure wholesome provision, and accepted righteous deeds.",
            bangla = "হে আল্লাহ! আমি আপনার নিকট উপকারী জ্ঞান, পবিত্র রিযিক এবং কবুলযোগ্য আমল প্রার্থনা করছি।",
            reference = "Sunan Ibn Majah 925"
        ),
        DuaItem(
            id = "d5",
            titleEn = "Steadfastness Upon Faith",
            titleBn = "দ্বীনের ওপর অবিচল থাকার দোয়া",
            titleAr = "دعاء الثبات على الدين",
            arabic = "يَا مُقَلِّبَ الْقُلُوبِ ثَبِّتْ قَلْبِي عَلَى دِينِكَ",
            transliteration = "Ya Muqallibal-qulub, thabbit qalbi 'ala dinik",
            english = "O Turner of the hearts, keep my heart firm upon Your religion.",
            bangla = "হে অন্তরসমূহের পরিবর্তনকারী! আমার অন্তরকে আপনার দ্বীনের ওপর অবিচল রাখুন।",
            reference = "Jami' at-Tirmidhi 2140"
        )
    )

    val morningAzkar: List<DhikrItem> = listOf(
        DhikrItem(
            id = "ma1",
            category = "Morning",
            arabic = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "Asbahna wa asbahal-mulku lillah, walhamdu lillah, la ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa Huwa 'ala kulli shay'in qadir",
            english = "We have reached the morning and at this very time all sovereignty belongs to Allah, and all praise is for Allah. None has the right to be worshipped except Allah alone, without partner; to Him belongs all sovereignty and praise, and He is over all things omnipotent.",
            bangla = "আমরা সকালে উপনীত হয়েছি এবং সমস্ত রাজত্ব আল্লাহরই জন্য। সমস্ত প্রশংসা আল্লাহর। আল্লাহ ছাড়া কোনো সত্য ইলাহ নেই, তিনি এক, তাঁর কোনো শরীক নেই। রাজত্ব ও প্রশংসা তাঁরই এবং তিনি সর্ববিষয়ে ক্ষমতাবান।",
            targetCount = 1,
            reference = "Sahih Muslim 2723"
        ),
        DhikrItem(
            id = "ma2",
            category = "Morning",
            arabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
            transliteration = "SubhanAllahi wa bihamdihi",
            english = "Glory and praise be to Allah.",
            bangla = "আল্লাহর পবিত্রতা ও প্রশংসা ঘোষণা করছি।",
            targetCount = 100,
            reference = "Sahih al-Bukhari 6405"
        ),
        DhikrItem(
            id = "ma3",
            category = "Morning",
            arabic = "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ",
            transliteration = "Hasbiyallahu la ilaha illa Huwa, 'alayhi tawakkaltu wa Huwa Rabbul-'Arshil-'Azim",
            english = "Allah is sufficient for me. There is no deity except Him. On Him I have relied, and He is the Lord of the Mighty Throne.",
            bangla = "আমার জন্য আল্লাহই যথেষ্ট, তিনি ছাড়া কোনো ইলাহ নেই। আমি তাঁরই ওপর ভরসা করি এবং তিনি মহান আরশের রব।",
            targetCount = 7,
            reference = "Quran 9:129 / Abu Dawud 5081"
        ),
        DhikrItem(
            id = "ma4",
            category = "Morning",
            arabic = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ",
            transliteration = "Bismillahil-ladhi la yadurru ma'as-mihi shay'un fil-ardi wa la fis-sama'i wa Huwas-Sami'ul-'Alim",
            english = "In the name of Allah with whose name nothing is harmed on earth nor in the heavens, and He is the All-Hearing, the All-Knowing.",
            bangla = "আল্লাহর নামে (শুরু করছি), যাঁর নামের বরকতে আসমান ও জমিনের কোনো কিছুই ক্ষতি করতে পারে না, তিনি সর্বশ্রোতা ও সর্বজ্ঞ।",
            targetCount = 3,
            reference = "Abu Dawud 5088, Tirmidhi 3388"
        )
    )

    val eveningAzkar: List<DhikrItem> = listOf(
        DhikrItem(
            id = "ea1",
            category = "Evening",
            arabic = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "Amsayna wa amsal-mulku lillah, walhamdu lillah, la ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamdu wa Huwa 'ala kulli shay'in qadir",
            english = "We have reached the evening and at this very time all sovereignty belongs to Allah, and all praise is for Allah. None has the right to be worshipped except Allah alone.",
            bangla = "আমরা সন্ধ্যায় উপনীত হয়েছি এবং সমস্ত রাজত্ব আল্লাহরই জন্য। সমস্ত প্রশংসা আল্লাহর। আল্লাহ ছাড়া কোনো সত্য ইলাহ নেই।",
            targetCount = 1,
            reference = "Sahih Muslim 2723"
        ),
        DhikrItem(
            id = "ea2",
            category = "Evening",
            arabic = "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",
            transliteration = "A'udhu bikalimatillahit-tammati min sharri ma khalaq",
            english = "I seek refuge in the perfect words of Allah from the evil of that which He has created.",
            bangla = "আমি আল্লাহর পরিপূর্ণ বাণীসমূহের মাধ্যমে তাঁর সৃষ্ট সকল কিছুর অনিষ্ট থেকে আশ্রয় প্রার্থনা করছি।",
            targetCount = 3,
            reference = "Sahih Muslim 2708"
        ),
        DhikrItem(
            id = "ea3",
            category = "Evening",
            arabic = "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ الَّذِي لَا إِلَهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ وَأَتُوبُ إِلَيْهِ",
            transliteration = "Astaghfirullahal-'Azim al-ladhi la ilaha illa Huwal-Hayyul-Qayyum wa atubu ilayh",
            english = "I seek forgiveness from Allah the Almighty, whom there is none worthy of worship except Him, the Living, the Sustainer, and I repent to Him.",
            bangla = "আমি মহান আল্লাহর নিকট ক্ষমা প্রার্থনা করছি, যিনি ছাড়া কোনো ইলাহ নেই, যিনি চিরঞ্জীব ও সর্বসত্তার ধারক, এবং তাঁরই দিকে তাওবা করছি।",
            targetCount = 3,
            reference = "Abu Dawud 1517, Tirmidhi 3577"
        )
    )

    val quranSurahs: List<QuranSurahSection> = listOf(
        QuranSurahSection(
            number = 1,
            nameArabic = "سُورَةُ الْفَاتِحَةِ",
            nameEnglish = "Al-Fatihah (The Opening)",
            nameBangla = "সূরা আল-ফাতিহা (সূচনা)",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "Bismillahir-Rahmanir-Rahim", "In the name of Allah, the Entirely Merciful, the Especially Merciful.", "পরম করুণাময় অসীম দয়ালু আল্লাহর নামে।"),
                QuranAyah(2, "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ", "Alhamdu lillahi Rabbil-'alamin", "All praise is due to Allah, Lord of the worlds.", "সমস্ত প্রশংসা জগতসমূহের প্রতিপালক আল্লাহর জন্য।"),
                QuranAyah(3, "الرَّحْمَٰنِ الرَّحِيمِ", "Ar-Rahmanir-Rahim", "The Entirely Merciful, the Especially Merciful.", "যিনি পরম করুণাময়, অতি দয়ালু।"),
                QuranAyah(4, "مَالِكِ يَوْمِ الدِّينِ", "Maliki yawmid-din", "Sovereign of the Day of Recompense.", "প্রতিদান দিবসের মালিক।"),
                QuranAyah(5, "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ", "Iyyaka na'budu wa iyyaka nasta'in", "It is You we worship and You we ask for help.", "আমরা কেবল আপনারই ইবাদত করি এবং কেবল আপনারই সাহায্য চাই।"),
                QuranAyah(6, "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ", "Ihdinas-siratal-mustaqim", "Guide us to the straight path.", "আমাদেরকে সরল পথ প্রদর্শন করুন।"),
                QuranAyah(7, "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ", "Siratal-ladhina an'amta 'alayhim ghayril-maghdubi 'alayhim wa lad-dallin", "The path of those upon whom You have bestowed favor, not of those who have evoked anger or of those who are astray.", "তাদের পথ, যাদেরকে আপনি নেয়ামত দান করেছেন; তাদের পথ নয় যারা অভিশপ্ত ও পথভ্রষ্ট হয়েছে।")
            )
        ),
        QuranSurahSection(
            number = 2,
            nameArabic = "آيَةُ الْكُرْسِيِّ (٢:٢٥٥)",
            nameEnglish = "Ayat al-Kursi (Al-Baqarah 2:255)",
            nameBangla = "আয়াতুল কুরসি (সূরা বাকারা ২:২৫৫)",
            revelationPlace = "Madinah",
            ayahs = listOf(
                QuranAyah(
                    255,
                    "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَّهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِّنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ",
                    "Allahu la ilaha illa Huwal-Hayyul-Qayyum, la ta'khudhuhu sinatun wa la nawm...",
                    "Allah - there is no deity except Him, the Ever-Living, the Sustainer of all existence. Neither drowsiness overtakes Him nor sleep. To Him belongs whatever is in the heavens and whatever is on the earth. Who is it that can intercede with Him except by His permission? He knows what is before them and what will be after them, and they encompass not a thing of His knowledge except for what He wills. His Kursi extends over the heavens and the earth, and their preservation tires Him not. And He is the Most High, the Most Great.",
                    "আল্লাহ—তিনি ব্যতীত কোনো উপাস্য নেই। তিনি চিরঞ্জীব, সর্বসত্তার ধারক। তাঁকে তন্দ্রা বা নিদ্রা স্পর্শ করে না। আসমান ও জমিনে যা কিছু আছে সবই তাঁর। তাঁর অনুমতি ব্যতীত কে তাঁর নিকট সুপারিশ করবে? তিনি তাদের সম্মুখ ও পশ্চাতের সবকিছু জানেন। তাঁর কুরসি আসমান ও জমিনকে পরিবেষ্টন করে আছে এবং এ দুয়ের রক্ষণাবেক্ষণ তাঁকে ক্লান্ত করে না। তিনি সুউচ্চ ও সুমহান।"
                )
            )
        ),
        QuranSurahSection(
            number = 94,
            nameArabic = "سُورَةُ الشَّرْحِ",
            nameEnglish = "Ash-Sharh (The Relief)",
            nameBangla = "সূরা আল-ইনশিরাহ (বক্ষ প্রশস্তকরণ)",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "أَلَمْ نَشْرَحْ لَكَ صَدْرَكَ", "Alam nashrah laka sadrak", "Did We not expand for you your breast?", "আমি কি আপনার বক্ষকে প্রশস্ত করে দিইনি?"),
                QuranAyah(2, "وَوَضَعْنَا عَنكَ وِزْرَكَ", "Wa wada'na 'anka wizrak", "And We removed from you your burden.", "এবং আমি আপনার থেকে আপনার বোঝা অপসারণ করেছি।"),
                QuranAyah(3, "الَّذِي أَنقَضَ ظَهْرَكَ", "Alladhi anqada zahrak", "Which had weighed upon your back.", "যা আপনার পৃষ্ঠদেশকে ভারাক্রান্ত করেছিল।"),
                QuranAyah(4, "وَرَفَعْنَا لَكَ ذِكْرَكَ", "Wa rafa'na laka dhikrak", "And raised high for you your repute.", "এবং আমি আপনার খ্যাতিকে উচ্চ মর্যাদা দিয়েছি।"),
                QuranAyah(5, "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا", "Fa inna ma'al-'usri yusra", "For indeed, with hardship will be ease.", "অবশ্যই কষ্টের সাথেই রয়েছে স্বস্তি।"),
                QuranAyah(6, "إِنَّ مَعَ الْعُسْرِ يُسْرًا", "Inna ma'al-'usri yusra", "Indeed, with hardship will be ease.", "নিশ্চয়ই কষ্টের সাথেই স্বস্তি রয়েছে।"),
                QuranAyah(7, "فَإِذَا فَرَغْتَ فَانصَبْ", "Fa idha faraghta fansab", "So when you have finished your duties, then stand up for worship.", "অতএব যখনই আপনি অবসর পাবেন, তখনই ইবাদতে পরিশ্রম করুন।"),
                QuranAyah(8, "وَإِلَىٰ رَبِّكَ فَارْغَب", "Wa ila Rabbika farghab", "And to your Lord direct your longing.", "এবং আপনার রবের প্রতি মনোনিবেশ করুন।")
            )
        ),
        QuranSurahSection(
            number = 103,
            nameArabic = "سُورَةُ الْعَصْرِ",
            nameEnglish = "Al-'Asr (The Declining Day)",
            nameBangla = "সূরা আল-আসর (সময়)",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "وَالْعَصْرِ", "Wal-'asr", "By time,", "মহাকালের শপথ,"),
                QuranAyah(2, "إِنَّ الْإِنسَانَ لَفِي خُسْرٍ", "Innal-insana lafi khusr", "Indeed, mankind is in loss,", "নিশ্চয়ই মানুষ ক্ষতির মধ্যে নিপতিত,"),
                QuranAyah(3, "إِلَّا الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ وَتَوَاصَوْا بِالْحَقِّ وَتَوَاصَوْا بِالصَّبْرِ", "Illal-ladhina amanu wa 'amilus-salihati wa tawasaw bil-haqqi wa tawasaw bis-sabr", "Except for those who have believed and done righteous deeds and advised each other to truth and advised each other to patience.", "তারা ব্যতীত যারা ঈমান এনেছে, সৎকর্ম করেছে এবং পরস্পরকে সত্য ও ধৈর্যের উপদেশ দিয়েছে।")
            )
        ),
        QuranSurahSection(
            number = 112,
            nameArabic = "سُورَةُ الْإِخْلَاصِ",
            nameEnglish = "Al-Ikhlas (The Sincerity)",
            nameBangla = "সূরা আল-ইখলাস",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "قُلْ هُوَ اللَّهُ أَحَدٌ", "Qul Huwallahu Ahad", "Say, 'He is Allah, Who is One,'", "বলুন, তিনি আল্লাহ, একক।"),
                QuranAyah(2, "اللَّهُ الصَّمَدُ", "Allahus-Samad", "Allah, the Eternal Refuge.", "আল্লাহ অমুখাপেক্ষী।"),
                QuranAyah(3, "لَمْ يَلِدْ وَلَمْ يُولَدْ", "Lam yalid wa lam yulad", "He neither begets nor is born,", "তিনি কাউকে জন্ম দেননি এবং কারও থেকে জন্ম নেননি।"),
                QuranAyah(4, "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ", "Wa lam yakun lahu kufuwan ahad", "Nor is there to Him any equivalent.", "এবং তাঁর সমতুল্য কেউ নেই।")
            )
        ),
        QuranSurahSection(
            number = 113,
            nameArabic = "سُورَةُ الْفَلَقِ",
            nameEnglish = "Al-Falaq (The Daybreak)",
            nameBangla = "সূরা আল-ফালাক",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ", "Qul a'udhu bi-Rabbil-falaq", "Say, 'I seek refuge in the Lord of daybreak'", "বলুন, আমি আশ্রয় প্রার্থনা করছি ভোরের রবের,"),
                QuranAyah(2, "مِن شَرِّ مَا خَلَقَ", "Min sharri ma khalaq", "From the evil of that which He created", "তাঁর সৃষ্ট সকল কিছুর অনিষ্ট থেকে,"),
                QuranAyah(3, "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ", "Wa min sharri ghasiqin idha waqab", "And from the evil of darkness when it settles", "রাতের অন্ধকারের অনিষ্ট থেকে যখন তা গভীর হয়,"),
                QuranAyah(4, "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ", "Wa min sharrin-naffathati fil-'uqad", "And from the evil of the blowers in knots", "গিরায় ফুঁকদানকারিনীদের অনিষ্ট থেকে,"),
                QuranAyah(5, "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ", "Wa min sharri hasidin idha hasad", "And from the evil of an envier when he envies.", "এবং হিংসুকের অনিষ্ট থেকে যখন সে হিংসা করে।")
            )
        ),
        QuranSurahSection(
            number = 114,
            nameArabic = "سُورَةُ النَّاسِ",
            nameEnglish = "An-Nas (Mankind)",
            nameBangla = "সূরা আন-নাস",
            revelationPlace = "Makkah",
            ayahs = listOf(
                QuranAyah(1, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ", "Qul a'udhu bi-Rabbin-nas", "Say, 'I seek refuge in the Lord of mankind,'", "বলুন, আমি আশ্রয় চাই মানুষের রবের,"),
                QuranAyah(2, "مَلِكِ النَّاسِ", "Malikin-nas", "The Sovereign of mankind,", "মানুষের অধিপতির,"),
                QuranAyah(3, "إِلَٰهِ النَّاسِ", "Ilahin-nas", "The God of mankind,", "মানুষের মাবুদের,"),
                QuranAyah(4, "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ", "Min sharril-waswasil-khannas", "From the evil of the retreating whisperer", "আত্মগোপনকারী কুমন্ত্রণাদাতার অনিষ্ট থেকে,"),
                QuranAyah(5, "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ", "Alladhi yuwaswisu fi sudurin-nas", "Who whispers into the breasts of mankind", "যে মানুষের অন্তরে কুমন্ত্রণা দেয়,"),
                QuranAyah(6, "مِنَ الْجِنَّةِ وَالنَّاسِ", "Minal-jinnati wan-nas", "From among the jinn and mankind.", "জিন ও মানুষের মধ্য থেকে।")
            )
        )
    )

    val ninetyNineNames: List<AllahNameItem> = listOf(
        AllahNameItem(1, "الرَّحْمَٰنُ", "Ar-Rahman", "The Entirely Merciful", "পরম করুণাময়"),
        AllahNameItem(2, "الرَّحِيمُ", "Ar-Rahim", "The Especially Merciful", "অতি দয়ালু"),
        AllahNameItem(3, "الْمَلِكُ", "Al-Malik", "The King and Owner of Dominion", "মহান অধিপতি"),
        AllahNameItem(4, "الْقُدُّوسُ", "Al-Quddus", "The Absolutely Pure", "মহা পবিত্র"),
        AllahNameItem(5, "السَّلَامُ", "As-Salam", "The Source of Peace and Perfection", "শান্তিদাতা"),
        AllahNameItem(6, "الْمُؤْمِنُ", "Al-Mu'min", "The Granter of Security", "নিরাপত্তা দানকারী"),
        AllahNameItem(7, "الْمُهَيْمِنُ", "Al-Muhaymin", "The Guardian, The Witness", "মহা রক্ষক"),
        AllahNameItem(8, "الْعَزِيزُ", "Al-Aziz", "The All Mighty", "সর্বশক্তিমান পরাক্রমশালী"),
        AllahNameItem(9, "الْجَبَّارُ", "Al-Jabbar", "The Compeller, The Restorer", "মহাপ্রতাপশালী"),
        AllahNameItem(10, "الْمُتَكَبِّرُ", "Al-Mutakabbir", "The Supreme, The Majestic", "সর্বশ্রেষ্ঠ ও গৌরবান্বিত"),
        AllahNameItem(11, "الْخَالِقُ", "Al-Khaliq", "The Creator", "সৃষ্টিকর্তা"),
        AllahNameItem(12, "الْبَارِئُ", "Al-Bari'", "The Evolver, Maker", "উদ্ভাবক"),
        AllahNameItem(13, "الْمُصَوِّرُ", "Al-Musawwir", "The Fashioner", "আকৃতি দানকারী"),
        AllahNameItem(14, "الْغَفَّارُ", "Al-Ghaffar", "The Constant Forgiver", "অতি ক্ষমাশীল"),
        AllahNameItem(15, "الْقَهَّارُ", "Al-Qahhar", "The All-Prevailing One", "মহাপরাক্রমশালী দমনকারী"),
        AllahNameItem(16, "الْوَهَّابُ", "Al-Wahhab", "The Supreme Bestower", "সর্বদা দানশীল"),
        AllahNameItem(17, "الرَّزَّاقُ", "Ar-Razzaq", "The Provider", "রিযিকদাতা"),
        AllahNameItem(18, "الْفَتَّاحُ", "Al-Fattah", "The Supreme Opener", "মহা বিজয়দাতা"),
        AllahNameItem(19, "الْعَلِيمُ", "Al-Alim", "The All-Knowing", "সর্বজ্ঞ"),
        AllahNameItem(20, "الْقَابِضُ", "Al-Qabid", "The Withholder", "সংকোচনকারী"),
        AllahNameItem(21, "الْبَاسِطُ", "Al-Basit", "The Extender", "প্রশস্তকারী"),
        AllahNameItem(22, "الْخَافِضُ", "Al-Khafid", "The Reducer", "অবনতকারী"),
        AllahNameItem(23, "الرَّافِعُ", "Ar-Rafi'", "The Exalter", "উন্নতকারী"),
        AllahNameItem(24, "الْمُعِزُّ", "Al-Mu'izz", "The Honourer", "সম্মানদাতা"),
        AllahNameItem(25, "الْمُذِلُّ", "Al-Mudhill", "The Dishonourer", "লাঞ্ছনাকারী"),
        AllahNameItem(26, "السَّمِيعُ", "As-Sami'", "The All-Hearing", "সর্বশ্রোতা"),
        AllahNameItem(27, "الْبَصِيرُ", "Al-Basir", "The All-Seeing", "সর্বদ্রষ্টা"),
        AllahNameItem(28, "الْحَكَمُ", "Al-Hakam", "The Impartial Judge", "মহাবিচারক"),
        AllahNameItem(29, "الْعَدْلُ", "Al-Adl", "The Utterly Just", "পরম ন্যায়পরায়ণ"),
        AllahNameItem(30, "اللَّطِيفُ", "Al-Latif", "The Subtle One, Most Gentle", "অতি সূক্ষ্মদর্শী"),
        AllahNameItem(31, "الْخَبِيرُ", "Al-Khabir", "The All-Aware", "সর্বজ্ঞাত"),
        AllahNameItem(32, "الْحَلِيمُ", "Al-Halim", "The Most Forbearing", "অতি সহনশীল"),
        AllahNameItem(33, "الْعَظِيمُ", "Al-Azim", "The Magnificent", "সুমহান"),
        AllahNameItem(34, "الْغَفُورُ", "Al-Ghafur", "The Great Forgiver", "ক্ষমাশীল"),
        AllahNameItem(35, "الشَّكُورُ", "Ash-Shakur", "The Most Appreciative", "গুণগ্রাহী"),
        AllahNameItem(36, "الْعَلِيُّ", "Al-Aliyy", "The Most High", "সর্বোচ্চ"),
        AllahNameItem(37, "الْكَبِيرُ", "Al-Kabir", "The Most Great", "সুমহান ও শ্রেষ্ঠ"),
        AllahNameItem(38, "الْحَفِيظُ", "Al-Hafiz", "The Preserver", "মহা সংরক্ষক"),
        AllahNameItem(39, "الْمُقِيتُ", "Al-Muqit", "The Sustainer", "খাদ্য ও শক্তিদাতা"),
        AllahNameItem(40, "الْحَسِيبُ", "Al-Hasib", "The Reckoner", "হিসাব গ্রহণকারী"),
        AllahNameItem(41, "الْجَلِيلُ", "Al-Jalil", "The Majestic", "মহিমান্বিত"),
        AllahNameItem(42, "الْكَرِيمُ", "Al-Karim", "The Most Generous", "মহান দাতা"),
        AllahNameItem(43, "الرَّقِيبُ", "Ar-Raqib", "The Watchful", "তত্ত্বাবধায়ক"),
        AllahNameItem(44, "الْمُجِيبُ", "Al-Mujib", "The Responsive One", "দোয়া কবুলকারী"),
        AllahNameItem(45, "الْوَاسِعُ", "Al-Wasi'", "The All-Encompassing", "সর্বব্যাপী"),
        AllahNameItem(46, "الْحَكِيمُ", "Al-Hakim", "The All-Wise", "মহা প্রজ্ঞাময়"),
        AllahNameItem(47, "الْوَدُودُ", "Al-Wadud", "The Most Loving", "পরম প্রেমময়"),
        AllahNameItem(48, "الْمَجِيدُ", "Al-Majid", "The Glorious", "অত্যন্ত গৌরবময়"),
        AllahNameItem(49, "الْبَاعِثُ", "Al-Ba'ith", "The Infuser of New Life", "পুনরুত্থানকারী"),
        AllahNameItem(50, "الشَّهِيدُ", "Ash-Shahid", "The All-Witnessing", "সর্বসাক্ষী"),
        AllahNameItem(51, "الْحَقُّ", "Al-Haqq", "The Absolute Truth", "পরম সত্য"),
        AllahNameItem(52, "الْوَكِيلُ", "Al-Wakil", "The Trustee", "কার্যনির্বাহী"),
        AllahNameItem(53, "الْقَوِيُّ", "Al-Qawiyy", "The All-Strong", "সর্বশক্তিমান"),
        AllahNameItem(54, "الْمَتِينُ", "Al-Matin", "The Firm, Steadfast", "সুদৃঢ়"),
        AllahNameItem(55, "الْوَلِيُّ", "Al-Waliyy", "The Protecting Associate", "অভিভাবক ও বন্ধু"),
        AllahNameItem(56, "الْحَمِيدُ", "Al-Hamid", "The Praiseworthy", "সকল প্রশংসার যোগ্য"),
        AllahNameItem(57, "الْمُحْصِي", "Al-Muhsi", "The All-Enumerating", "সর্বহিসাব সংরক্ষণকারী"),
        AllahNameItem(58, "الْمُبْدِئُ", "Al-Mubdi'", "The Originator", "আদি স্রষ্টা"),
        AllahNameItem(59, "الْمُعِيدُ", "Al-Mu'id", "The Restorer", "পুনঃসৃষ্টিকারী"),
        AllahNameItem(60, "الْمُحْيِي", "Al-Muhyi", "The Giver of Life", "জীবন দানকারী"),
        AllahNameItem(61, "الْمُمِيتُ", "Al-Mumit", "The Bringer of Death", "মৃত্যু দানকারী"),
        AllahNameItem(62, "الْحَيُّ", "Al-Hayy", "The Ever-Living", "চিরঞ্জীব"),
        AllahNameItem(63, "الْقَيُّومُ", "Al-Qayyum", "The Sustainer", "সর্বসত্তার ধারক"),
        AllahNameItem(64, "الْوَاجِدُ", "Al-Wajid", "The Perceiver", "অভাবমুক্ত ও প্রাপ্ত"),
        AllahNameItem(65, "الْمَاجِدُ", "Al-Majid", "The Illustrious", "মহান ও মর্যাদাবান"),
        AllahNameItem(66, "الْوَاحِدُ", "Al-Wahid", "The One", "একক"),
        AllahNameItem(67, "الْأَحَدُ", "Al-Ahad", "The Unique, Only One", "অদ্বিতীয় এক"),
        AllahNameItem(68, "الصَّمَدُ", "As-Samad", "The Eternal Refuge", "অমুখাপেক্ষী"),
        AllahNameItem(69, "الْقَادِرُ", "Al-Qadir", "The Capable, Omnipotent", "সর্বশক্তিমান"),
        AllahNameItem(70, "الْمُقْتَدِرُ", "Al-Muqtadir", "The Powerful", "পূর্ণ ক্ষমতাবান"),
        AllahNameItem(71, "الْمُقَدِّمُ", "Al-Muqaddim", "The Expediter", "অগ্রবর্তীকারী"),
        AllahNameItem(72, "الْمُؤَخِّرُ", "Al-Mu'akhkhir", "The Delayer", "পশ্চাদ্বর্তীকারী"),
        AllahNameItem(73, "الْأَوَّلُ", "Al-Awwal", "The First", "অনাদি"),
        AllahNameItem(74, "الْآخِرُ", "Al-Akhir", "The Last", "অনন্ত"),
        AllahNameItem(75, "الظَّاهِرُ", "Az-Zahir", "The Manifest", "প্রকাশ্য"),
        AllahNameItem(76, "الْبَاطِنُ", "Al-Batin", "The Hidden One", "অদৃশ্য ও গুপ্ত"),
        AllahNameItem(77, "الْوَالِي", "Al-Wali", "The Governor", "অধিপতি"),
        AllahNameItem(78, "الْمُتَعَالِي", "Al-Muta'ali", "The Self Exalted", "সুমহান ও সমুন্নত"),
        AllahNameItem(79, "الْبَرُّ", "Al-Barr", "The Source of All Goodness", "পরম কল্যাণময়"),
        AllahNameItem(80, "التَّوَّابُ", "At-Tawwab", "The Ever-Pardoning", "তওবা কবুলকারী"),
        AllahNameItem(81, "الْمُنْتَقِمُ", "Al-Muntaqim", "The Avenger", "প্রতিশোধ গ্রহণকারী"),
        AllahNameItem(82, "الْعَفُوُّ", "Al-Afuww", "The Pardoner", "মহা ক্ষমাকারী"),
        AllahNameItem(83, "الرَّءُوفُ", "Ar-Ra'uf", "The Most Kind", "অতি স্নেহশীল"),
        AllahNameItem(84, "مَالِكُ الْمُلْكِ", "Malik-ul-Mulk", "Master of the Kingdom", "সমগ্র রাজত্বের মালিক"),
        AllahNameItem(85, "ذُو الْجَلَالِ وَالْإِكْرَامِ", "Dhul-Jalali wal-Ikram", "Possessor of Glory and Honour", "মহিমা ও সম্মানের অধিকারী"),
        AllahNameItem(86, "الْمُقْسِطُ", "Al-Muqsit", "The Equitable", "ন্যায়বিচারক"),
        AllahNameItem(87, "الْجَامِعُ", "Al-Jami'", "The Gatherer", "একত্রিতকারী"),
        AllahNameItem(88, "الْغَنِيُّ", "Al-Ghaniyy", "The Self-Sufficient", "অভাবমুক্ত"),
        AllahNameItem(89, "الْمُغْنِي", "Al-Mughni", "The Enricher", "অভাব দূরকারী"),
        AllahNameItem(90, "الْمَانِعُ", "Al-Mani'", "The Withholder", "প্রতিরোধকারী"),
        AllahNameItem(91, "الضَّارُّ", "Ad-Darr", "The Distresser", "ক্ষতির মালিক"),
        AllahNameItem(92, "النَّافِعُ", "An-Nafi'", "The Propitious, Benefactor", "কল্যাণ দানকারী"),
        AllahNameItem(93, "النُّورُ", "An-Nur", "The Light", "মহা জ্যোতি"),
        AllahNameItem(94, "الْهَادِي", "Al-Hadi", "The Guide", "পথপ্রদর্শক"),
        AllahNameItem(95, "الْبَدِيعُ", "Al-Badi'", "The Incomparable Originator", "অতুলনীয় স্রষ্টা"),
        AllahNameItem(96, "الْبَاقِي", "Al-Baqi", "The Ever-Surviving", "চিরস্থায়ী"),
        AllahNameItem(97, "الْوَارِثُ", "Al-Warith", "The Inheritor", "চূড়ান্ত উত্তরাধিকারী"),
        AllahNameItem(98, "الرَّشِيدُ", "Ar-Rashid", "The Guide to the Right Path", "সঠিক পথের দিশারী"),
        AllahNameItem(99, "الصَّبُورُ", "As-Sabur", "The Forbearing, Patient", "অসীম ধৈর্যশীল")
    )

    fun dailyHadith(dayOfYear: Int): HadithItem = hadiths[dayOfYear % hadiths.size]

    fun dailyDua(dayOfYear: Int): DuaItem = duas[dayOfYear % duas.size]
}
