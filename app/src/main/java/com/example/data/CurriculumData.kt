package com.example.data

import com.example.BuildConfig
import java.util.Calendar

object CurriculumData {
    val classNames: List<String> = listOf(
        "PP1 Alpha",
        "PP2 Beta",
        "Grade 1 Alpha",
        "Grade 2 Beta",
        "Grade 3 Gamma",
        "Grade 4 Gamma",
        "Grade 5 Alpha",
        "Grade 6 Beta",
        "Grade 7 Eta",
        "Grade 8 Alpha",
        "Grade 9 Beta"
    )

    val learnersByClass: Map<String, List<String>> = linkedMapOf(
        "PP1 Alpha" to listOf(
            "Aaliyah Wanjiru", "Brian Ochieng", "Chloe Chebet", "Dylan Mwangi",
            "Elsa Auma", "Fadhili Hassan", "Giselle Njoki", "Hector Kiprop"
        ),
        "PP2 Beta" to listOf(
            "Ian Kariuki", "Jasmine Akinyi", "Kyle Barasa", "Leila Mohamed",
            "Milo Kiplagat", "Nia Muthoni", "Owen Mutua", "Pendo Zawadi"
        ),
        "Grade 1 Alpha" to listOf(
            "Abdi Hassan", "Beatrice Wanjiku", "Caleb Kiprop", "Diana Achieng",
            "Emmanuel Mutiso", "Fiona Chepngeno", "George Kamau", "Halima Omar"
        ),
        "Grade 2 Beta" to listOf(
            "Amani Mwangi", "Baraka Oloo", "Careen Achieng", "Dennis Kariuki",
            "Eunice Wafula", "Felix Omondi", "Grace Nduta", "Hassan Ali"
        ),
        "Grade 3 Gamma" to listOf(
            "Irene Nyambura", "Juma Bakari", "Kendra Cherono", "Laban Njoroge",
            "Miriam Nekesa", "Nathaniel Kiptoo", "Oprah Adhiambo", "Patrick Mwenda"
        ),
        "Grade 4 Gamma" to listOf(
            "Imani Wekesa", "Jacob Kiplagat", "Karen Moraa", "Liam Githinji",
            "Mary Auma", "Noah Kimani", "Pauline Wairimu", "Rashid Juma"
        ),
        "Grade 5 Alpha" to listOf(
            "Alice Muthoni", "Benson Kilonzo", "Clara Jepchirchir", "Daniel Ochieng",
            "Evelyn Wangari", "Francis Otieno", "Gloria Chebet", "Henry Waithaka"
        ),
        "Grade 6 Beta" to listOf(
            "Isaac Korir", "Joan Akoth", "Kenneth Muriithi", "Lilian Nafula",
            "Martin Gitonga", "Nadia Salim", "Oscar Kipchumba", "Priscilla Nyokabi"
        ),
        "Grade 7 Eta" to listOf(
            "Achieng Otieno", "Brian Kamau", "Cynthia Wanjiru", "David Mutua",
            "Esther Akinyi", "Faith Njeri", "Gideon Kiprop", "Hellen Atieno"
        ),
        "Grade 8 Alpha" to listOf(
            "Ian Odhiambo", "Joy Chebet", "Kevin Maina", "Lucy Wambui",
            "Mercy Naliaka", "Nelson Barasa", "Olive Muthoni", "Peter Ouma"
        ),
        "Grade 9 Beta" to listOf(
            "Quincy Omondi", "Ruth Njoki", "Samuel Karanja", "Tabitha Cherop",
            "Umar Abdullahi", "Valerie Moraa", "Victor Mwangi", "Winnie Anyango"
        )
    )

    val prePrimarySubjects: List<SubjectInfo> = listOf(
        SubjectInfo("lang_pp", "Language Activities"),
        SubjectInfo("math_pp", "Mathematical Activities"),
        SubjectInfo("env_pp", "Environmental Activities"),
        SubjectInfo("psy_pp", "Creative Activities"),
        SubjectInfo("rel_pp", "Religious Education Activities")
    )

    private val lowerPrimarySchemeSubjects: List<SubjectInfo> = listOf(
        SubjectInfo("eng_p", "English"),
        SubjectInfo("kis_p", "Kiswahili"),
        SubjectInfo("indig_p", "Indigenous Language"),
        SubjectInfo("math_p", "Mathematics"),
        SubjectInfo("env_p", "Environmental Activities"),
        SubjectInfo("crt_p", "Creative Activities"),
        SubjectInfo("rel_p", "Religious Education")
    )

    private val upperPrimarySchemeSubjects: List<SubjectInfo> = listOf(
        SubjectInfo("eng_p", "English"),
        SubjectInfo("kis_p", "Kiswahili"),
        SubjectInfo("math_p", "Mathematics"),
        SubjectInfo("env_p", "Science & Technology"),
        SubjectInfo("agri", "Agriculture & Nutrition"),
        SubjectInfo("sost", "Social Studies"),
        SubjectInfo("crt_p", "Creative Arts"),
        SubjectInfo("rel_p", "Religious Education")
    )

    private val juniorSchoolSchemeSubjects: List<SubjectInfo> = listOf(
        SubjectInfo("eng", "English"),
        SubjectInfo("kis", "Kiswahili"),
        SubjectInfo("math", "Mathematics"),
        SubjectInfo("isci", "Integrated Science"),
        SubjectInfo("agri", "Agriculture & Nutrition"),
        SubjectInfo("sost", "Social Studies"),
        SubjectInfo("ptech", "Pre-Technical Studies"),
        SubjectInfo("arts", "Creative Arts & Sports"),
        SubjectInfo("reled", "Religious Education")
    )

    val subjects: List<SubjectInfo> = listOf(
        SubjectInfo("math", "Mathematics"),
        SubjectInfo("eng", "English"),
        SubjectInfo("kis", "Kiswahili"),
        SubjectInfo("isci", "Integrated Science"),
        SubjectInfo("sost", "Social Studies"),
        SubjectInfo("agri", "Agriculture & Nutrition")
    )

    fun subjectsForClass(className: String): List<SubjectInfo> =
        when (val grade = ElimuUtils.gradeOf(className)) {
            "PP1", "PP2" -> prePrimarySubjects
            "Grade 1", "Grade 2", "Grade 3" -> lowerPrimarySchemeSubjects
            "Grade 4", "Grade 5", "Grade 6" -> upperPrimarySchemeSubjects
            else -> juniorSchoolSchemeSubjects
        }

    fun resolveSubjectCodeForClass(className: String, preferredCode: String?): String {
        val list = subjectsForClass(className)
        if (preferredCode != null && list.any { it.code == preferredCode }) return preferredCode
        val stem = preferredCode?.substringBefore("_")?.lowercase()
        if (!stem.isNullOrBlank()) {
            list.firstOrNull { it.code.substringBefore("_").lowercase() == stem }?.let { return it.code }
        }
        return list.firstOrNull()?.code ?: "math"
    }

    fun subjectNameForTimetableLabel(className: String, timetableLabel: String): String {
        val subjects = subjectsForClass(className)
        val norm = timetableLabel.trim().lowercase()
        if (norm.isBlank()) return subjects.firstOrNull()?.name ?: "Mathematics"
        subjects.firstOrNull { it.name.equals(norm, ignoreCase = true) }?.let { return it.name }
        return when {
            "math" in norm -> subjects.firstOrNull { "math" in it.name.lowercase() }
            "english" in norm || "literacy" in norm -> subjects.firstOrNull { "english" in it.name.lowercase() || "language activities" in it.name.lowercase() }
            "indigenous" in norm -> subjects.firstOrNull { "indigenous" in it.name.lowercase() } ?: subjects.firstOrNull { "kiswahili" in it.name.lowercase() }
            "kiswahili" in norm -> subjects.firstOrNull { "kiswahili" in it.name.lowercase() || "language" in it.name.lowercase() }
            "science" in norm -> subjects.firstOrNull { "science" in it.name.lowercase() }
            "environment" in norm -> subjects.firstOrNull { "environment" in it.name.lowercase() }
            "agri" in norm -> subjects.firstOrNull { "agri" in it.name.lowercase() }
            "social" in norm -> subjects.firstOrNull { "social" in it.name.lowercase() }
            "relig" in norm || "ppi" in norm -> subjects.firstOrNull { "relig" in it.name.lowercase() }
            "creative" in norm || "psychomotor" in norm -> subjects.firstOrNull { "creative" in it.name.lowercase() || "psychomotor" in it.name.lowercase() }
            "pre-tech" in norm -> subjects.firstOrNull { "pre-tech" in it.name.lowercase() }
            else -> subjects.firstOrNull()
        }?.name ?: subjects.firstOrNull()?.name ?: "Mathematics"
    }

    /** KICD PWPER rationalized weekly lesson allocations; null means teacher choice. */
    fun recommendedLessonsPerWeek(className: String, subject: String): Int? {
        val grade = ElimuUtils.gradeOf(className)
        return when (grade) {
            "PP1", "PP2" -> mapOf(
                "Language Activities" to 5,
                "Mathematical Activities" to 5,
                "Environmental Activities" to 5,
                "Creative Activities" to 6,
                "Psychomotor & Creative Activities" to 6,
                "Religious Education Activities" to 3
            )[subject]
            "Grade 1", "Grade 2", "Grade 3" -> mapOf(
                "English" to 5,
                "Kiswahili" to 4,
                "Indigenous Language" to 2,
                "Mathematics" to 5,
                "Environmental Activities" to 4,
                "Creative Activities" to 6,
                "Creative Arts & Movement" to 6,
                "Religious Education" to 3
            )[subject]
            "Grade 4", "Grade 5", "Grade 6" -> mapOf(
                "English" to 5,
                "Kiswahili" to 4,
                "Mathematics" to 5,
                "Science & Technology" to 4,
                "Agriculture & Nutrition" to 4,
                "Social Studies" to 3,
                "Creative Arts" to 6,
                "Creative Arts & Movement" to 6,
                "Religious Education" to 3
            )[subject]
            "Grade 7", "Grade 8", "Grade 9" -> mapOf(
                "English" to 5,
                "Kiswahili" to 4,
                "Mathematics" to 5,
                "Integrated Science" to 5,
                "Agriculture & Nutrition" to 4,
                "Agriculture" to 4,
                "Social Studies" to 4,
                "Pre-Technical Studies" to 4,
                "Creative Arts & Sports" to 5,
                "Religious Education" to 4
            )[subject]
            else -> null
        }
    }

    enum class TimetableTier {
        LOWER,          // PP1, PP2, Grade 1, Grade 2, Grade 3
        UPPER_PRIMARY,  // Grade 4, Grade 5, Grade 6
        JUNIOR_SCHOOL   // Grade 7, Grade 8, Grade 9
    }

    data class TimetableColumnDef(
        val headerLabel: String,
        val timeRange: String,
        val period: Int? = null,
        val special: String? = null
    )

    val timetable: List<TimetableSlot> = listOf(
        TimetableSlot("8:20", "Mathematics", "Grade 7 Eta"),
        TimetableSlot("10:25", "Integrated Science", "Grade 7 Eta"),
        TimetableSlot("2:00", "Mathematics", "Grade 8 Alpha")
    )

    val timetableDays: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI")

    val lowerTimetableColumns: List<TimetableColumnDef> = listOf(
        TimetableColumnDef("8.20 / 9.00", "8.20 / 9.00", period = 1),
        TimetableColumnDef("9.00 / 9.40", "9.00 / 9.40", period = 2),
        TimetableColumnDef("9.40 / 10.00", "9.40 / 10.00", special = "BREAK"),
        TimetableColumnDef("10.00 / 10.40", "10.00 / 10.40", period = 3),
        TimetableColumnDef("10.40 / 11.20", "10.40 / 11.20", period = 4),
        TimetableColumnDef("11.20 / 11.40", "11.20 / 11.40", special = "BREAK"),
        TimetableColumnDef("11.40 / 12.20", "11.40 / 12.20", period = 5),
        TimetableColumnDef("12.20 / 1.00", "12.20 / 1.00", period = 6)
    )

    val upperTimetableColumns: List<TimetableColumnDef> = listOf(
        TimetableColumnDef("8:20 AM /\n8:55 AM", "8:20 AM / 8:55 AM", period = 1),
        TimetableColumnDef("8:55 AM /\n9:30 AM", "8:55 AM / 9:30 AM", period = 2),
        TimetableColumnDef("9:30 AM /\n9:50 AM", "9:30 AM / 9:50 AM", special = "BREAK"),
        TimetableColumnDef("9:50 AM /\n10:25 AM", "9:50 AM / 10:25 AM", period = 3),
        TimetableColumnDef("10:25 AM /\n11:00 AM", "10:25 AM / 11:00 AM", period = 4),
        TimetableColumnDef("11:00 AM /\n11:25 AM", "11:00 AM / 11:25 AM", special = "BREAK"),
        TimetableColumnDef("11:25 AM /\n12:00 PM", "11:25 AM / 12:00 PM", period = 5),
        TimetableColumnDef("12:00 PM /\n12:35 PM", "12:00 PM / 12:35 PM", period = 6),
        TimetableColumnDef("12:35 PM /\n2:00 PM", "12:35 PM / 2:00 PM", special = "LUNCH"),
        TimetableColumnDef("2:00 PM /\n2:35 PM", "2:00 PM / 2:35 PM", period = 7),
        TimetableColumnDef("2:35 PM /\n4:00 PM", "2:35 PM / 4:00 PM", period = 8)
    )

    fun timetableTierFor(className: String): TimetableTier {
        val grade = ElimuUtils.gradeOf(className)
        return when {
            grade.startsWith("PP") -> TimetableTier.LOWER
            grade in setOf("Grade 1", "Grade 2", "Grade 3") -> TimetableTier.LOWER
            grade in setOf("Grade 4", "Grade 5", "Grade 6") -> TimetableTier.UPPER_PRIMARY
            else -> TimetableTier.JUNIOR_SCHOOL
        }
    }

    fun timetableColumnsFor(className: String): List<TimetableColumnDef> =
        if (timetableTierFor(className) == TimetableTier.LOWER) lowerTimetableColumns else upperTimetableColumns

    fun learningAreasFor(className: String): List<String> {
        val grade = ElimuUtils.gradeOf(className)
        return when (timetableTierFor(className)) {
            TimetableTier.LOWER -> if (grade.startsWith("PP")) {
                listOf(
                    "LANGUAGE ACTIVITIES",
                    "MATHEMATICAL ACTIVITIES",
                    "ENVIRONMENTAL ACTIVITIES",
                    "PSYCHOMOTOR & CREATIVE",
                    "RELIGIOUS ACTIVITIES",
                    "PPI"
                )
            } else {
                listOf(
                    "LITERACY ACTIVITIES",
                    "INDIGENOUS LANGUAGE",
                    "ENGLISH LANGUAGE",
                    "KISWAHILI LANGUAGE",
                    "MATHEMATICAL ACTIVITIES",
                    "ENVIRONMENTAL ACTIVITIES",
                    "CREATIVE ACTIVITIES",
                    "RELIGIOUS ACTIVITIES",
                    "PPI"
                )
            }
            TimetableTier.UPPER_PRIMARY -> listOf(
                "MATHEMATICS",
                "ENGLISH",
                "KISWAHILI",
                "SCIENCE & TECHNOLOGY",
                "AGRICULTURE & NUTRITION",
                "SOCIAL STUDIES",
                "CREATIVE ARTS",
                "RELIGIOUS EDUCATION",
                "PPI"
            )
            TimetableTier.JUNIOR_SCHOOL -> listOf(
                "MATHEMATICS",
                "ENGLISH",
                "KISWAHILI",
                "INTEGRATED SCIENCE",
                "AGRICULTURE",
                "SOCIAL STUDIES",
                "PRE-TECHNICAL STUDIES",
                "CREATIVE ARTS & SPORTS",
                "RELIGIOUS EDUCATION",
                "PPI"
            )
        }
    }

    private val prePrimarySampleSchedule: Map<String, List<String>> = mapOf(
        "MON" to listOf("MATHEMATICAL ACTIVITIES", "LANGUAGE ACTIVITIES", "ENVIRONMENTAL ACTIVITIES", "CREATIVE ACTIVITIES", "RELIGIOUS ACTIVITIES", "PPI"),
        "TUE" to listOf("LANGUAGE ACTIVITIES", "MATHEMATICAL ACTIVITIES", "PSYCHOMOTOR & CREATIVE", "ENVIRONMENTAL ACTIVITIES", "RELIGIOUS ACTIVITIES", "LANGUAGE ACTIVITIES"),
        "WED" to listOf("MATHEMATICAL ACTIVITIES", "ENVIRONMENTAL ACTIVITIES", "LANGUAGE ACTIVITIES", "PSYCHOMOTOR & CREATIVE", "CREATIVE ACTIVITIES", "RELIGIOUS ACTIVITIES"),
        "THU" to listOf("LANGUAGE ACTIVITIES", "MATHEMATICAL ACTIVITIES", "ENVIRONMENTAL ACTIVITIES", "PSYCHOMOTOR & CREATIVE", "MATHEMATICAL ACTIVITIES", "CREATIVE ACTIVITIES"),
        "FRI" to listOf("PPI", "MATHEMATICAL ACTIVITIES", "LANGUAGE ACTIVITIES", "ENVIRONMENTAL ACTIVITIES", "PSYCHOMOTOR & CREATIVE", "RELIGIOUS ACTIVITIES")
    )

    /** Bundled names are prototype fixtures, never a production class roster. */
    fun learnersForClass(className: String): List<String> =
        if (BuildConfig.DEBUG) learnersByClass[className].orEmpty() else emptyList()

    private val lowerPrimarySampleSchedule: Map<String, List<String>> = mapOf(
        "MON" to listOf("MATHEMATICAL ACTIVITIES", "ENGLISH LANGUAGE", "KISWAHILI LANGUAGE", "ENVIRONMENTAL ACTIVITIES", "LITERACY ACTIVITIES", "CREATIVE ACTIVITIES"),
        "TUE" to listOf("ENGLISH LANGUAGE", "MATHEMATICAL ACTIVITIES", "LITERACY ACTIVITIES", "INDIGENOUS LANGUAGE", "ENVIRONMENTAL ACTIVITIES", "RELIGIOUS ACTIVITIES"),
        "WED" to listOf("MATHEMATICAL ACTIVITIES", "KISWAHILI LANGUAGE", "ENGLISH LANGUAGE", "ENVIRONMENTAL ACTIVITIES", "CREATIVE ACTIVITIES", "LITERACY ACTIVITIES"),
        "THU" to listOf("KISWAHILI LANGUAGE", "MATHEMATICAL ACTIVITIES", "ENGLISH LANGUAGE", "RELIGIOUS ACTIVITIES", "INDIGENOUS LANGUAGE", "ENVIRONMENTAL ACTIVITIES"),
        "FRI" to listOf("PPI", "MATHEMATICAL ACTIVITIES", "ENGLISH LANGUAGE", "KISWAHILI LANGUAGE", "CREATIVE ACTIVITIES", "LITERACY ACTIVITIES")
    )

    private val upperPrimarySampleSchedule: Map<String, List<String>> = mapOf(
        "MON" to listOf("MATHEMATICS", "ENGLISH", "KISWAHILI", "SCIENCE & TECHNOLOGY", "SOCIAL STUDIES", "AGRICULTURE & NUTRITION", "CREATIVE ARTS", "RELIGIOUS EDUCATION"),
        "TUE" to listOf("ENGLISH", "MATHEMATICS", "SCIENCE & TECHNOLOGY", "KISWAHILI", "AGRICULTURE & NUTRITION", "SOCIAL STUDIES", "RELIGIOUS EDUCATION", "CREATIVE ARTS"),
        "WED" to listOf("MATHEMATICS", "KISWAHILI", "ENGLISH", "SOCIAL STUDIES", "SCIENCE & TECHNOLOGY", "CREATIVE ARTS", "AGRICULTURE & NUTRITION", "MATHEMATICS"),
        "THU" to listOf("SCIENCE & TECHNOLOGY", "MATHEMATICS", "ENGLISH", "KISWAHILI", "RELIGIOUS EDUCATION", "SOCIAL STUDIES", "CREATIVE ARTS", "AGRICULTURE & NUTRITION"),
        "FRI" to listOf("PPI", "MATHEMATICS", "ENGLISH", "KISWAHILI", "SCIENCE & TECHNOLOGY", "AGRICULTURE & NUTRITION", "SOCIAL STUDIES", "CREATIVE ARTS")
    )

    private val juniorSchoolSampleSchedule: Map<String, List<String>> = mapOf(
        "MON" to listOf("MATHEMATICS", "ENGLISH", "INTEGRATED SCIENCE", "KISWAHILI", "SOCIAL STUDIES", "AGRICULTURE", "PRE-TECHNICAL STUDIES", "CREATIVE ARTS & SPORTS"),
        "TUE" to listOf("ENGLISH", "MATHEMATICS", "AGRICULTURE", "INTEGRATED SCIENCE", "KISWAHILI", "RELIGIOUS EDUCATION", "SOCIAL STUDIES", "PRE-TECHNICAL STUDIES"),
        "WED" to listOf("MATHEMATICS", "INTEGRATED SCIENCE", "ENGLISH", "PRE-TECHNICAL STUDIES", "KISWAHILI", "SOCIAL STUDIES", "CREATIVE ARTS & SPORTS", "AGRICULTURE"),
        "THU" to listOf("KISWAHILI", "MATHEMATICS", "INTEGRATED SCIENCE", "ENGLISH", "AGRICULTURE", "PRE-TECHNICAL STUDIES", "RELIGIOUS EDUCATION", "SOCIAL STUDIES"),
        "FRI" to listOf("PPI", "MATHEMATICS", "ENGLISH", "INTEGRATED SCIENCE", "KISWAHILI", "CREATIVE ARTS & SPORTS", "AGRICULTURE", "SOCIAL STUDIES")
    )

    fun seedEditableTimetable(): List<TimetableEntry> = classNames.flatMap { className ->
        val grade = ElimuUtils.gradeOf(className)
        val tier = timetableTierFor(className)
        val cols = timetableColumnsFor(className).filter { it.period != null }
        val schedule = when (tier) {
            TimetableTier.LOWER -> if (grade.startsWith("PP")) prePrimarySampleSchedule else lowerPrimarySampleSchedule
            TimetableTier.UPPER_PRIMARY -> upperPrimarySampleSchedule
            TimetableTier.JUNIOR_SCHOOL -> juniorSchoolSampleSchedule
        }
        timetableDays.flatMap { day ->
            val daySubjects = schedule[day].orEmpty()
            cols.mapIndexed { idx, col ->
                TimetableEntry(
                    className = className,
                    day = day,
                    period = col.period!!,
                    time = col.timeRange,
                    subject = daySubjects.getOrElse(idx) { "" }
                )
            }
        }
    }

    val curriculum: List<CurriculumItem> = listOf(
        CurriculumItem(
            id = 0,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.2",
            subStrand = "Water Conservation",
            lessons = 7,
            outcomes = listOf(
                "describe drip irrigation as a way of conserving water",
                "carry out drip irrigation to conserve water",
                "appreciate use of drip irrigation to conserve water in farming"
            ),
            experiences = listOf(
                "watch video clips or use print media or observe drip irrigation in neighbouring households to guide them discuss drip irrigation concept",
                "innovate drip irrigation equipment using water pipes and available containers and use the drip irrigation in gardening activities.",
                "make use of the innovative drip irrigation equipment in watering crops to appreciate its role in water conservation."
            ),
            kiq = "How do we use drip irrigation to conserve water?",
            competencies = "Creativity and imagination: creativity skills in experimenting new ideas while innovating drip irrigation equipment.",
            values = "Responsibility: undertaking tasks allocated in the innovative drip irrigation project.",
            pcis = "Safety of self and others as the learners handle and work with tools and equipment in innovating drip irrigation."
        ),
        CurriculumItem(
            id = 1,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.3",
            subStrand = "Fuel Conservation",
            lessons = 7,
            outcomes = listOf(
                "identify types of fuels used at home",
                "conserve fuels during cooking",
                "appreciate the importance of conserving fuel to minimise wastage of resources"
            ),
            experiences = listOf(
                "discuss to enumerate the types of fuels such as charcoal, firewood, gas and kerosene used at home",
                "practise ways of conserving fuels such as putting off fire when done and using fuel efficient equipment when cooking",
                "discuss and make presentations on importance of conserving fuels to minimise wastage."
            ),
            kiq = "How does reducing fuel wastage conserve our resources?",
            competencies = "Critical thinking and problem solving: evaluation and decision making skills as learners explore ways of reducing wastage in use of fuels.",
            values = "Responsibility: solving problems proactively as learners use fuels conservatively.",
            pcis = "Safety of self and others as learners use fuels and related fires."
        ),
        CurriculumItem(
            id = 2,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.4",
            subStrand = "Conserving Wild Animals",
            lessons = 8,
            outcomes = listOf(
                "identify small wild animals that destroy crops",
                "construct and use a scarecrow to scare off small wild animals from crops",
                "appreciate the importance of living better with small wild animals"
            ),
            experiences = listOf(
                "brainstorm and share experiences on small wild animals such as birds, hares, squirrels and monkeys that destroy crops",
                "discuss, construct a scarecrow using locally available materials and place the scarecrows in the immediate environment to scare off small wild animals",
                "discuss and make presentations on importance of coexisting with small world animals in the environment."
            ),
            kiq = "How can we scare off small wild animals from crop enterprises?",
            competencies = "Creativity and imagination: observation and experimentation skills as learners construct scarecrow to scare off wild animals.",
            values = "Responsibility: engaging in assigned roles and duties as learners construct the scarecrow to scare off wild animals.",
            pcis = "Conservation of biodiversity as learners construct scarecrow to scare off wild animals without killing them."
        ),
        CurriculumItem(
            id = 3,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.1",
            subStrand = "Direct Sowing of Tiny Seeds",
            lessons = 8,
            outcomes = listOf(
                "identify crops established through direct sowing of tiny seeds",
                "sow tiny seeds in a finely prepared seedbed",
                "adopt direct sowing in establishment of food crops"
            ),
            experiences = listOf(
                "discuss to enumerate food crops such as carrots and millet that are established through direct sowing of tiny seeds (crops that do not require transplanting)",
                "sow the tiny seeds in a finely prepared ground or container seedbed",
                "take care of the tiny seeded crops in a seedbed to adopt the use of direct sowing in food production"
            ),
            kiq = "How does direct sowing of tiny seeds enhance food production process?",
            competencies = "Learning to learn: own reflection as learners establish tiny seeds in a prepared seedbed.",
            values = "Respect: accommodation of diverse opinions while the learners undertake seed bed preparation tasks.",
            pcis = "Food and nutritional security as learners grow crops on prepared seedbeds to contribute to food availability at household level."
        ),
        CurriculumItem(
            id = 4,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.2",
            subStrand = "Growing Fruits",
            lessons = 16,
            outcomes = listOf(
                "identify fruits that can grow the locality",
                "grow a fruit crop suited in the locality",
                "appreciate the importance of consuming fruits for nutrition"
            ),
            experiences = listOf(
                "brainstorm and share information on different types of fruits that can grow in their locality",
                "establish and take care of a fruit crop that can suitably grow in the locality such as woody fruit tree (for example, tree tomato and guava) and climbing fruit crops (such as passion fruit, kiwi, grapes, blackberries, raspberries)",
                "harvest ripe fruits for consumption to appreciate their importance in the body."
            ),
            kiq = "How do we grow fruits?",
            competencies = "Self-efficacy: self- confidence as learners realise the benefit of growing own fruit crops for consumption.",
            values = "Responsibility: as learners take care of growing fruit crops.",
            pcis = "Health promotion awareness as learners appreciate the importance of consuming fruits."
        ),
        CurriculumItem(
            id = 5,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.3",
            subStrand = "Uses of Domestic Animals",
            lessons = 8,
            outcomes = listOf(
                "identify types of domestic animals in the community",
                "relate various domestic animals to their uses",
                "appreciate the importance of domestic animals for food production"
            ),
            experiences = listOf(
                "share experiences on the types of domestic animals (cattle, sheep, goats, poultry) found in their community and their uses",
                "match the domestic animals to their uses (cattle, sheep, goat and poultry)",
                "make class presentations using photos or other visuals on importance of domestic animals in food production."
            ),
            kiq = "How do domestic animals contribute to food production?",
            competencies = "Self-efficacy: self-confidence as learners make presentations on uses of domestic animals.",
            values = "Respect: open mindedness as learners listen and accommodate others opinions during presentations on importance of domestic animals.",
            pcis = "Animal welfare as the learners appreciate importance of domestic animals to humans."
        ),
        CurriculumItem(
            id = 6,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.4",
            subStrand = "Balanced Meal",
            lessons = 9,
            outcomes = listOf(
                "explain importance of eating a balanced meal",
                "select food from different food groups to make a balanced meal",
                "appreciate the importance of eating a balanced meal"
            ),
            experiences = listOf(
                "discuss or use digital devices to search for importance of eating a balanced meal (variety and proportion)",
                "select foods from locally available foods to comprise a balanced meal (energy giving, body building and protective foods)",
                "keep a journal for one week on meals they take to appreciate the importance of a balanced meal."
            ),
            kiq = "How does a balanced meal impact on health?",
            competencies = "Communication and collaboration: team work as learners contribute in the discussion on importance of a balanced meal.",
            values = "Unity: collaboration with others as learners select foods to comprise balanced meal.",
            pcis = "Health awareness promotion as learners discuss the importance of eating a balanced meal."
        ),
        CurriculumItem(
            id = 7,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "3.0",
            strand = "Hygiene Practices",
            subStrandNo = "3.1",
            subStrand = "Personal Hygiene",
            lessons = 10,
            outcomes = listOf(
                "identify healthy practices that promote personal hygiene",
                "apply healthy practices that promote personal hygiene",
                "embrace healthy practices to promote personal hygiene in daily life"
            ),
            experiences = listOf(
                "brainstorm and enumerate practices that promote personal hygiene such as hand washing, use of personal protective equipment and use of clean water",
                "demonstrate appropriate practices that promote personal hygiene such as hand washing, use of personal protective equipment and use of clean water",
                "keep a day-to-day activity log of various hygiene practices for a specified period of time to embrace personal health promotion."
            ),
            kiq = "How does personal hygiene promote good health?",
            competencies = "Self-efficacy: skills in enhancement of self-outlook for self and others through personal hygiene practices.",
            values = "Responsibility: taking charge of own body as they practise personal hygiene and use personal protective equipment.",
            pcis = "Prevention of communicable diseases as learners practise personal hygiene."
        ),
        CurriculumItem(
            id = 8,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "3.0",
            strand = "Hygiene Practices",
            subStrandNo = "3.2",
            subStrand = "Domestic Hygiene",
            lessons = 9,
            outcomes = listOf(
                "describe the various methods used for cleaning home environment",
                "use appropriate methods to clean home environment",
                "appreciate a clean environment in promoting domestic hygiene"
            ),
            experiences = listOf(
                "discuss the methods of cleaning home environment such as mopping, dusting, sweeping and disposal of refuse",
                "apply the methods such as mopping, dusting, sweeping and disposal of refuse to maintain hygiene in the environment",
                "maintain clean living environment using applicable methods in their classroom contexts while using improvised and locally available resources."
            ),
            kiq = "How can we maintain hygiene in the home environment?",
            competencies = "Creativity and imagination: thoughtful choices as learners use improvised and locally available cleaning resources.",
            values = "Responsibility: accountability as learners engage in activities of cleaning home environment.",
            pcis = "Environmental awareness as learners maintain clean healthy environment."
        ),
        CurriculumItem(
            id = 9,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "3.0",
            strand = "Hygiene Practices",
            subStrandNo = "3.3",
            subStrand = "Cleaning Personal Protective Equipment",
            lessons = 9,
            outcomes = listOf(
                "identify personal protective equipment in day to day life",
                "clean personal protective equipment for hygiene purposes",
                "appreciate clean personal protective equipment in promoting hygiene"
            ),
            experiences = listOf(
                "search for information or observe a demonstration to identify common personal protective equipment such as gloves, dust masks, gumboots, headgear, overall and canvas shoes",
                "apply appropriate methods to clean personal protective equipment such as gumboots or canvas shoes",
                "make display of cleaned personal protective equipment to appreciate and promote hygiene."
            ),
            kiq = "How does cleaning of personal protective equipment promote hygiene?",
            competencies = "Digital literacy: use of digital technology as learners search for information on personal protective equipment.",
            values = "Responsibility: safety and care of self as learners clean personal protective equipment.",
            pcis = "Personal safety as learners exercise caution while undertaking cleaning activity."
        ),
        CurriculumItem(
            id = 10,
            grade = "Grade 4",
            subject = "Agriculture",
            strandNo = "4.0",
            strand = "Production Techniques",
            subStrandNo = "4.1",
            subStrand = "Making Tacking Stitches",
            lessons = 11,
            outcomes = listOf(
                "identify the types of tacking stitches in sewing",
                "make an item using tacking stitches",
                "appreciate the importance of tacking stitches"
            ),
            experiences = listOf(
                "observe samples of tacking stitches (even tacking; long and short tacking) used in sewing",
                "make sample item such as a handkerchief or clothing for a scarecrow using tacking (even tacking or long and short taking) stitches",
                "make presentations using a display of sample items to appreciate the importance of tacking stitches."
            ),
            kiq = "How can we use tacking stitches in making items?",
            competencies = "Creativity and imagination: experimentation skills as learners observe, innovate and try out on tacking stitches.",
            values = "Unity: display of team spirit as learners share resources in the making of tacking stitches.",
            pcis = "Safety of self and others as learners use needles and other sharp tools in sewing task."
        ),
        CurriculumItem(
            id = 11,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.1",
            subStrand = "Controlling Soil Pollution",
            lessons = 7,
            outcomes = listOf(
                "explain the causes of soil pollution in gardening",
                "control soil pollution in the home environment",
                "demonstrate responsibility in using safe farming practises to conserve the soil"
            ),
            experiences = listOf(
                "search and watch a video clip or print media on causes of soil pollution and then share experiences on causes of soil pollution such as wastewater, excessive use of artificial fertilizers, agricultural chemicals, and plastic wastes.",
                "engage in safe soil pollution control practises such as safe disposal of household wastewater, used chemical containers, and plastic wastes.",
                "create awareness messages against improper disposal of wastewater, dumping of soil pollutants, used chemical containers and plastic wastes, and use of correct types and amounts of farm chemicals and fertilizers."
            ),
            kiq = "How can household practises cause soil pollution?",
            competencies = "Citizenship: civic skills as learners promote control of soil pollution to enhance soil conservation in the community.",
            values = "Patriotism: awareness of own responsibility as the learners engage in activities that promote soil pollution control.",
            pcis = "Environmental conservation as learners protect soil against pollution."
        ),
        CurriculumItem(
            id = 12,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.2",
            subStrand = "Constructing Water Retention Structures",
            lessons = 8,
            outcomes = listOf(
                "describe how surface run-off can be used in gardening",
                "construct water retention structures to conserve surface runoff",
                "adopt utilisation of surface run-off in gardening"
            ),
            experiences = listOf(
                "search for information and discuss how surface run-off can be conserved in structures such as water retention ditches and water retention pits for gardening.",
                "construct retention ditches or retention pits for water conservation.",
                "establish a crop of their choice such as a banana sucker, sugarcane, napier grass, or arrowroot to adopt the utilisation of surface run-off in gardening."
            ),
            kiq = "1. How can surface run-off be conserved for gardening purposes? 2. How does the construction of water retention structures conserve water?",
            competencies = "Critical thinking and Problem-solving: decision-making skills as learners construct water retention structures to control run-off.",
            values = "Unity: collaboration with others as learners engage in project activities to construct water retention structures.",
            pcis = "Environmental protection as learners construct water retention structures to harness run-off and use it in gardening activities."
        ),
        CurriculumItem(
            id = 13,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.3",
            subStrand = "Conserving Food Nutrients",
            lessons = 9,
            outcomes = listOf(
                "identify ways of conserving vitamins and minerals in vegetables",
                "conserve vitamins and minerals in vegetables",
                "adopt conservation of vitamins and minerals in vegetables"
            ),
            experiences = listOf(
                "search for information and discuss on ways of conserving vitamins and minerals in vegetables such as washing, peeling, cutting, cooking time, and covering.",
                "conserve vitamins and minerals in vegetables during food handling, preparation, and cooking.",
                "Discuss and make presentations on how they can adopt appropriate ways of handling, preparing, and cooking vegetables to conserve vitamins and minerals."
            ),
            kiq = "How do we conserve vitamins and minerals in vegetables?",
            competencies = "Learning to learn: carrying out research and sharing information on ways of conserving food nutrients.",
            values = "Integrity: prudent use of resources as learners conserve food nutrients.",
            pcis = "Health promotion as learners conserve nutrients in food production processes."
        ),
        CurriculumItem(
            id = 14,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.4",
            subStrand = "Growing Trees",
            lessons = 8,
            outcomes = listOf(
                "explain the importance of trees in conserving the environment",
                "plant trees to conserve the environment",
                "adopt tree planting as a way of conserving the environment"
            ),
            experiences = listOf(
                "search for information on the importance of trees and make presentations in class to share their findings.",
                "plant at least one tree either from seeds, seedlings or cuttings.",
                "take care of the seedlings until it is fully established to adopt tree planting for conservation of the environment."
            ),
            kiq = "How can growing trees conserve the environment?",
            competencies = "Citizenship: active community life skills as learners plant trees to conserve the environment.",
            values = "Patriotism: loving the country by conserving the environment through tree planting.",
            pcis = "Environmental protection as learners establish trees in the community to enhance the environment."
        ),
        CurriculumItem(
            id = 15,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.2",
            subStrand = "Selected Crop Management Practises",
            lessons = 8,
            outcomes = listOf(
                "explain management practises carried out on crops",
                "carry out management practises in crop production",
                "appreciate the importance of various management practises in crop production"
            ),
            experiences = listOf(
                "watch a video, or a demonstration on management practises (gapping, thinning, weeding, earthing-up).",
                "carry out selected management practises (gapping, thinning, weeding through physical methods, earthing-up).",
                "make class presentations on the importance of the selected management practises in crop production."
            ),
            kiq = "How can we carry out management practises in crop production?",
            competencies = "Self-efficacy: effective communication skills as learners make presentations on importance of selected crop management practises.",
            values = "Respect: open-mindedness as learners appreciate the opinions of others during presentations",
            pcis = "Safety and security for self and others in the use of tools and equipment to carry out crop management practises."
        ),
        CurriculumItem(
            id = 16,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "3.0",
            strand = "Hygiene Practises",
            subStrandNo = "3.1",
            subStrand = "Hygiene in Rearing Animals",
            lessons = 9,
            outcomes = listOf(
                "describe hygiene practises in rearing domestic animals",
                "carry out hygiene practises in rearing domestic animals",
                "appreciate importance of hygiene practises in rearing domestic animals"
            ),
            experiences = listOf(
                "search for information on hygienic practises (clean feeders and waterers, clean and well-ventilated houses, clean animal) in rearing domestic animals such as pets.",
                "carry out appropriate hygiene practises in rearing domestic animals such as cleaning feeders, waterers, cleaning animal structures.",
                "make a class presentation on the importance of hygiene in rearing domestic animals."
            ),
            kiq = "How can we maintain hygiene while rearing animals?",
            competencies = "Learning to Learn: sharing learnt knowledge as learners apply information to carry out hygiene in animal rearing practises.",
            values = "Responsibility: engaging in assigned roles while carrying out hygiene practises in rearing domestic animals.",
            pcis = "Animal welfare as learners observe hygiene practises in rearing domestic animals."
        ),
        CurriculumItem(
            id = 17,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "4.0",
            strand = "Production Techniques",
            subStrandNo = "4.1",
            subStrand = "Knitting Skills",
            lessons = 10,
            outcomes = listOf(
                "describe knitting stitches used in making household articles",
                "knit various articles for household use",
                "embrace knitting skills in making household articles"
            ),
            experiences = listOf(
                "use digital devices or real materials or print media to identify basic knitting stitches (purl and knit).",
                "knit a simple household article such as a tool bag, scarf, gloves, mats, or table wipers.",
                "display knitted work to embrace the use of knitted articles for household use."
            ),
            kiq = "How do you knit an article for household use?",
            competencies = "Creativity and imagination: experimenting skills as learners knit a household article using basic knitting stitches.",
            values = "Integrity: prudent use of materials and equipment in the knitting of household articles.",
            pcis = "Safety of self and others as learners use sharp knitting tools."
        ),
        CurriculumItem(
            id = 18,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "4.0",
            strand = "Production Techniques",
            subStrandNo = "4.2",
            subStrand = "Constructing Framed Suspended Garden",
            lessons = 10,
            outcomes = listOf(
                "describe a framed suspended garden for growing crops",
                "construct a framed structure for a suspended garden",
                "embrace the use of framed suspended gardens for growing crops"
            ),
            experiences = listOf(
                "search for photos, videos, and illustrations on framed suspended gardens to describe how they are constructed.",
                "innovate and construct framed suspended gardens using locally available materials such as wires, wooden planks, metal bars, and poles.",
                "establish a crop on the constructed framed suspended garden to embrace their use in growing crops."
            ),
            kiq = "How are framed suspended gardens constructed?",
            competencies = "Creativity and imagination: experimenting skills as learners innovate framed suspended gardens.",
            values = "Unity: team work as learners undertake the project for the construction of a framed suspended garden.",
            pcis = "Environmental awareness as learners utilise limited space when constructing framed suspended gardens."
        ),
        CurriculumItem(
            id = 19,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "4.0",
            strand = "Production Techniques",
            subStrandNo = "4.3",
            subStrand = "Adding Value to Crop Produce",
            lessons = 8,
            outcomes = listOf(
                "explain ways of adding value on crop produce",
                "add value to a selected crop produce",
                "appreciate the importance of value addition on crop produce"
            ),
            experiences = listOf(
                "discuss ways of adding value to crop produce such as potatoes, cassava, groundnuts, simsim, sweet potatoes, and pumpkin.",
                "process a provided sample of crop produce such as potatoes, cassava, groundnuts, simsim, sweet potatoes and pumpkin to add value using appropriate methods like drying and frying.",
                "compare the processed crop produce to raw crop produce in terms of monetary value and storage life to appreciate the importance of value addition."
            ),
            kiq = "Why do we add value to crop produce? How can we add value to crop produce?",
            competencies = "Critical thinking and Problem-solving: evaluation and decision-making skills as learners carry out value addition to selected crop produce.",
            values = "Integrity: applying laid down procedures when learners ethically process crop produce to add value.",
            pcis = "Food and nutrition security as learners process crop produce for value addition."
        ),
        CurriculumItem(
            id = 20,
            grade = "Grade 7",
            subject = "Agriculture",
            strandNo = "4.0",
            strand = "Production Techniques",
            subStrandNo = "4.4",
            subStrand = "Making Homemade Soap",
            lessons = 8,
            outcomes = listOf(
                "identify the forms of soap used at the household level",
                "make homemade soap using natural ingredients",
                "embrace homemade soap for household use"
            ),
            experiences = listOf(
                "brainstorm and share experiences on forms of soap (liquid, cake/bar, paste, powder) used at the household level.",
                "use natural ingredients such as ashes, salt, water, animal fats, or plant oils to make soap.",
                "use the homemade soap to maintain cleanliness at the household level."
            ),
            kiq = "How can we make soap using natural ingredients?",
            competencies = "Critical thinking and Problem-solving: open-mindedness and creativity skills as learners make homemade soap using natural ingredients.",
            values = "Responsibility: engaging in assigned roles while making homemade soap.",
            pcis = "Financial literacy as learners save on costs by using locally available resources to make homemade soap."
        ),
        CurriculumItem(
            id = 21,
            grade = "Grade 2",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.1",
            subStrand = "Number Concept",
            lessons = null,
            outcomes = listOf(
                "identify numbers 1 to 100 in symbols in different situations",
                "represent numbers 1 to 100 using concrete objects from the environment",
                "play number games using number cards or digital devices",
                "appreciate the use of numbers in real-life situations"
            ),
            experiences = listOf(
                "Recognise and read numbers 1 to 100 from number cards or charts",
                "collect safe concrete objects from the environment",
                "count concrete objects of given numbers in symbols",
                "match a group of objects to their number value",
                "in turns, discuss, choose, and play number games using number cards or digital devices"
            ),
            kiq = "How can we represent numbers using objects?",
            competencies = "",
            values = "",
            pcis = ""
        ),
        CurriculumItem(
            id = 22,
            grade = "Grade 2",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.2",
            subStrand = "Whole Numbers",
            lessons = null,
            outcomes = listOf(
                "count numbers forward up to 100 in different situations",
                "count numbers backward from the number 50",
                "read and write numbers 1 to 100 in symbols in different situations",
                "identify the place value of numbers in ones and tens",
                "read and write numbers 1 to 20 in words",
                "work out missing numbers in number patterns up to 100",
                "appreciate number patterns in playing number games"
            ),
            experiences = listOf(
                "Count numbers forward up to 100 starting from any point",
                "count numbers backward from 50 starting from any point",
                "recognise and read numbers 1 to 100 in symbols from number cards or charts",
                "name and write the numbers in the place value of ones and tens",
                "discuss the place value of digits written on the number cards",
                "read and write numbers 1 to 20 in words",
                "work out missing numbers in number patterns up to 100",
                "make number patterns and share with peers",
                "play games involving whole numbers using digital devices or other resources",
                "improvise place value apparatus by use of place value tins and pockets from locally available materials",
                "play a game of putting number cards in place value tins or pockets (ones and tens) according to the place value of digits"
            ),
            kiq = "How do we get the next number in a number pattern?",
            competencies = "",
            values = "",
            pcis = ""
        ),
        CurriculumItem(
            id = 23,
            grade = "Grade 2",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.3",
            subStrand = "Addition",
            lessons = null,
            outcomes = listOf(
                "add a 2-digit number to a 1-digit number without and with regrouping with the sum not exceeding 100",
                "add a 2-digit number to a 2-digit number without and with regrouping, with the sum not exceeding 100",
                "add two multiples of 10 whose sum does not exceed 100",
                "work out missing numbers in patterns involving the addition of whole numbers up to 100",
                "appreciate the addition of numbers in real-life situations"
            ),
            experiences = listOf(
                "Write addition sentences given in horizontal form into vertical form according to place value",
                "add a 2-digit number to a 1-digit number without regrouping",
                "use number cards to add a 2-digit number to a 1-digit number with regrouping",
                "in teams, discuss and come up with different ways of adding two 2-digit numbers without and with regrouping",
                "add 2 multiples of ten whose sum does not exceed 100",
                "work with peers and make patterns using numbers up to 100 and share with others",
                "play games with peers involving addition using digital devices or other resources"
            ),
            kiq = "1. How are horizontal addition sentences written vertically? 2. When do we regroup during addition?",
            competencies = "",
            values = "",
            pcis = ""
        ),
        CurriculumItem(
            id = 24,
            grade = "Grade 2",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.4",
            subStrand = "Subtraction",
            lessons = null,
            outcomes = listOf(
                "subtract a 1-digit number from a 2-digit number without regrouping",
                "subtract a 2-digit number from a 2-digit number without and with regrouping",
                "subtract a lower multiple of 10 from a higher multiple of 10",
                "work out missing numbers in patterns involving subtraction up to 100",
                "appreciate the subtraction of numbers in real-life situations"
            ),
            experiences = listOf(
                "Subtract a 1-digit number from a 2-digit number without regrouping",
                "subtract a 2-digit number from a 2-digit number without regrouping using place value apparatus",
                "subtract a 2-digit number from a 2-digit number with regrouping using place value apparatus",
                "subtract lower multiples of 10 from higher multiples of 10 using number cards",
                "in teams, discuss and work out missing numbers in patterns involving subtraction up to 100"
            ),
            kiq = "How do you work out missing numbers in number patterns involving subtraction?",
            competencies = "",
            values = "",
            pcis = ""
        ),
        CurriculumItem(
            id = 25,
            grade = "Grade 1",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.1",
            subStrand = "Pre-number Activities",
            lessons = 8,
            outcomes = listOf(
                "sort objects according to similar attributes in different situations",
                "pair and match objects in the environment",
                "order objects according to size in ascending and descending order"
            ),
            experiences = listOf(
                "collect safe concrete objects from the immediate environment and sort them by colour, size, or shape",
                "match objects according to likeness or use in pairs",
                "arrange objects from smallest to largest and vice versa"
            ),
            kiq = "How can we group and order objects in our environment?",
            competencies = "Critical thinking and problem solving: sorting and classifying objects.",
            values = "Responsibility: caring for learning materials after activities.",
            pcis = "Safety as learners handle concrete objects."
        ),
        CurriculumItem(
            id = 26,
            grade = "Grade 1",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.2",
            subStrand = "Whole Numbers",
            lessons = 12,
            outcomes = listOf(
                "count numbers forward up to 50 and backward from 30",
                "represent numbers 1 to 50 using concrete objects",
                "read and write numbers 1 to 50 in symbols"
            ),
            experiences = listOf(
                "count forward and backward using number songs and counters",
                "match number cards with corresponding groups of objects",
                "trace and write numbers 1 to 50 in symbols"
            ),
            kiq = "How do we count objects around us?",
            competencies = "Communication and collaboration: counting together in groups.",
            values = "Unity: taking turns during number games.",
            pcis = "Environmental awareness using locally available counters."
        ),
        CurriculumItem(
            id = 27,
            grade = "Grade 3",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.1",
            subStrand = "Number Concept",
            lessons = 8,
            outcomes = listOf(
                "use ordinal numbers to identify positions from 1st to 20th",
                "read and write numbers 1 to 1000 in symbols",
                "appreciate the use of positions in real-life situations"
            ),
            experiences = listOf(
                "line up learners or objects and identify their positions 1st to 20th",
                "read number cards up to 1000 and arrange them in order",
                "play digital or card games involving ordinal positions"
            ),
            kiq = "How do we tell the position of an object in a line?",
            competencies = "Self-efficacy: confidence in identifying positions.",
            values = "Respect: accommodating peers during outdoor ordering activities.",
            pcis = "Social cohesion through group games."
        ),
        CurriculumItem(
            id = 28,
            grade = "Grade 3",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.2",
            subStrand = "Whole Numbers",
            lessons = 12,
            outcomes = listOf(
                "count forward and backward up to 1000",
                "identify place value of numbers up to hundreds",
                "work out missing numbers in number patterns up to 1000"
            ),
            experiences = listOf(
                "use abacus and place value tins to represent ones, tens, and hundreds",
                "create and complete increasing and decreasing number patterns",
                "read and write numbers up to 100 in words"
            ),
            kiq = "How does place value help us read big numbers?",
            competencies = "Learning to learn: building place value models.",
            values = "Integrity: accurate recording of place values.",
            pcis = "Financial literacy through counting play money."
        ),
        CurriculumItem(
            id = 29,
            grade = "Grade 5",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.1",
            subStrand = "Soil Conservation",
            lessons = 8,
            outcomes = listOf(
                "identify sites for soil improvement in the school or community",
                "construct organic waste pits to improve soil fertility",
                "appreciate the importance of organic manure in farming"
            ),
            experiences = listOf(
                "walk around the school compound to identify eroded or poor soil sites",
                "dig and fill an organic waste pit with kitchen and garden refuse",
                "apply decomposed organic manure on a school garden plot"
            ),
            kiq = "How can organic waste improve our soil?",
            competencies = "Critical thinking and problem solving: turning waste into manure.",
            values = "Responsibility: maintaining the school compost pit.",
            pcis = "Environmental conservation and waste management."
        ),
        CurriculumItem(
            id = 30,
            grade = "Grade 5",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.2",
            subStrand = "Water Conservation",
            lessons = 8,
            outcomes = listOf(
                "describe ways of conserving water in farming",
                "practise mulching and shading to conserve soil moisture",
                "appreciate water conservation in crop production"
            ),
            experiences = listOf(
                "observe mulched and unmulched garden beds and compare soil moisture",
                "apply dry grass or leaves as mulch around growing crops",
                "construct simple shades over newly transplanted seedlings"
            ),
            kiq = "How does mulching keep water in the soil?",
            competencies = "Creativity and imagination: improvising garden shades.",
            values = "Responsibility: caring for young plants.",
            pcis = "Climate change adaptation and water conservation."
        ),
        CurriculumItem(
            id = 31,
            grade = "Grade 6",
            subject = "Agriculture",
            strandNo = "1.0",
            strand = "Conservation of Resources",
            subStrandNo = "1.1",
            subStrand = "Controlling Soil Erosion",
            lessons = 9,
            outcomes = listOf(
                "identify types of soil erosion in the environment",
                "control splash, sheet, rill, and gulley erosion using appropriate methods",
                "appreciate the role of soil conservation in food production"
            ),
            experiences = listOf(
                "observe photos or local sites showing splash, sheet, rill, and gulley erosion",
                "plant cover crops and construct gabions or trash lines on sloppy ground",
                "present findings on how vegetation protects topsoil"
            ),
            kiq = "How can we prevent topsoil from being washed away?",
            competencies = "Citizenship: conserving community land.",
            values = "Patriotism: protecting national soil resources.",
            pcis = "Environmental protection and disaster risk reduction."
        ),
        CurriculumItem(
            id = 32,
            grade = "Grade 6",
            subject = "Agriculture",
            strandNo = "2.0",
            strand = "Food Production Processes",
            subStrandNo = "2.1",
            subStrand = "Seedbed Preparation",
            lessons = 8,
            outcomes = listOf(
                "identify types of seedbeds that conserve moisture",
                "prepare sunken beds or shallow pits for growing crops",
                "adopt moisture-conserving seedbeds in dry areas"
            ),
            experiences = listOf(
                "discuss how sunken beds retain water compared to raised beds",
                "prepare a sunken seedbed and plant drought-tolerant vegetables",
                "monitor crop growth and water retention in the prepared bed"
            ),
            kiq = "Which seedbed types work best where rainfall is low?",
            competencies = "Critical thinking and problem solving: selecting suitable seedbeds.",
            values = "Unity: working in teams during bed preparation.",
            pcis = "Food and nutrition security."
        ),
        CurriculumItem(
            id = 33,
            grade = "Grade 8",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.1",
            subStrand = "Integers",
            lessons = 8,
            outcomes = listOf(
                "identify integers in different real-life situations",
                "represent integers on a number line",
                "carry out addition, subtraction, multiplication, and division of integers"
            ),
            experiences = listOf(
                "discuss real-life contexts using positive and negative numbers such as temperature and elevation",
                "use a number line to add and subtract positive and negative integers",
                "solve word problems involving combined operations on integers"
            ),
            kiq = "Where do we use negative numbers in daily life?",
            competencies = "Critical thinking and problem solving: interpreting signed quantities.",
            values = "Integrity: accuracy in mathematical calculations.",
            pcis = "Financial literacy (profit, loss, credit, and debt)."
        ),
        CurriculumItem(
            id = 34,
            grade = "Grade 8",
            subject = "Integrated Science",
            strandNo = "1.0",
            strand = "Mixtures, Elements and Compounds",
            subStrandNo = "1.1",
            subStrand = "Elements and Compounds",
            lessons = 9,
            outcomes = listOf(
                "distinguish between elements and compounds",
                "write chemical symbols for common elements",
                "appreciate the applications of elements and compounds in daily life"
            ),
            experiences = listOf(
                "examine models or samples of common elements and compounds",
                "match common elements such as oxygen, carbon, iron, and sodium to their symbols",
                "discuss everyday uses of compounds such as water and table salt"
            ),
            kiq = "How do elements combine to form compounds?",
            competencies = "Learning to learn: interpreting chemical symbols.",
            values = "Responsibility: safe handling of laboratory specimens.",
            pcis = "Laboratory safety and chemical awareness."
        ),
        CurriculumItem(
            id = 35,
            grade = "Grade 9",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Numbers",
            subStrandNo = "1.1",
            subStrand = "Matrices",
            lessons = 10,
            outcomes = listOf(
                "identify the order of a matrix in real-life contexts",
                "add and subtract matrices of the same order",
                "multiply a matrix by a scalar and apply matrices to solve problems"
            ),
            experiences = listOf(
                "organise tabular data such as league tables or class scores into rows and columns",
                "perform addition, subtraction, and scalar multiplication on 2x2 matrices",
                "interpret matrix entries in real-world scenarios"
            ),
            kiq = "How can matrices help us organise and compare data?",
            competencies = "Critical thinking and problem solving: structuring multi-variable data.",
            values = "Responsibility: careful verification of row-column operations.",
            pcis = "Digital literacy and data organisation."
        ),
        CurriculumItem(
            id = 36,
            grade = "Grade 9",
            subject = "Integrated Science",
            strandNo = "1.0",
            strand = "Mixtures, Elements and Compounds",
            subStrandNo = "1.1",
            subStrand = "Structure of the Atom",
            lessons = 10,
            outcomes = listOf(
                "describe the structure of an atom and its sub-atomic particles",
                "determine atomic number and mass number of elements",
                "draw electron arrangements of the first twenty elements"
            ),
            experiences = listOf(
                "construct models showing protons, neutrons, and electrons in an atom",
                "use the periodic table to determine atomic and mass numbers",
                "draw energy level diagrams for elements 1 to 20"
            ),
            kiq = "What makes atoms of different elements unique?",
            competencies = "Creativity and imagination: building 3D atomic models.",
            values = "Unity: collaborating in laboratory groups.",
            pcis = "Health and safety in handling model materials."
        ),
        CurriculumItem(
            id = 37,
            grade = "PP1",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Pre-Number Activities",
            subStrandNo = "1.1",
            subStrand = "Sorting and Grouping",
            lessons = 6,
            outcomes = listOf(
                "identify different objects in the environment",
                "sort objects according to colour and size",
                "enjoy sorting and grouping objects during play"
            ),
            experiences = listOf(
                "collect safe concrete objects such as bottle tops, leaves, and blocks",
                "sort objects into groups of similar colour or size",
                "sing sorting songs while arranging play materials"
            ),
            kiq = "Which objects look the same?",
            competencies = "Critical thinking and problem solving: identifying similarities and differences.",
            values = "Responsibility: putting play materials away neatly.",
            pcis = "Safety when handling small learning objects."
        ),
        CurriculumItem(
            id = 38,
            grade = "PP1",
            subject = "Mathematics",
            strandNo = "2.0",
            strand = "Numbers",
            subStrandNo = "2.1",
            subStrand = "Rote Counting",
            lessons = 8,
            outcomes = listOf(
                "rote count numbers 1 to 10 in sequence",
                "count concrete objects up to 5",
                "appreciate counting through rhymes and games"
            ),
            experiences = listOf(
                "recite number rhymes and finger plays from 1 to 10",
                "touch and count up to 5 familiar classroom objects",
                "clap or jump while counting steps in outdoor play"
            ),
            kiq = "How many objects can you count?",
            competencies = "Communication and collaboration: reciting rhymes with peers.",
            values = "Unity: taking turns in counting games.",
            pcis = "Health and physical activity through movement games."
        ),
        CurriculumItem(
            id = 39,
            grade = "PP2",
            subject = "Mathematics",
            strandNo = "1.0",
            strand = "Pre-Number Activities",
            subStrandNo = "1.1",
            subStrand = "Ordering and Sequencing",
            lessons = 6,
            outcomes = listOf(
                "arrange objects according to size from smallest to largest",
                "create simple repeating patterns using two attributes",
                "appreciate patterns in the environment"
            ),
            experiences = listOf(
                "order sticks, cups, or blocks from shortest to tallest",
                "make alternating colour or shape patterns with beads and bottle tops",
                "identify patterns on clothes and classroom charts"
            ),
            kiq = "What comes next in the pattern?",
            competencies = "Creativity and imagination: designing simple patterns.",
            values = "Respect: sharing materials with classmates.",
            pcis = "Environmental awareness using natural materials."
        ),
        CurriculumItem(
            id = 40,
            grade = "PP2",
            subject = "Mathematics",
            strandNo = "2.0",
            strand = "Numbers",
            subStrandNo = "2.1",
            subStrand = "Number Recognition and Value",
            lessons = 8,
            outcomes = listOf(
                "recognise number symbols 1 to 20",
                "match number symbols 1 to 20 with corresponding quantities",
                "write number symbols 1 to 10 neatly"
            ),
            experiences = listOf(
                "trace number flashcards in sand trays and air",
                "match number cards to sets of counters up to 20",
                "play number hopscotch and digital matching games"
            ),
            kiq = "How do we match a number card to objects?",
            competencies = "Self-efficacy: confidence in recognising and writing numbers.",
            values = "Responsibility: caring for number flashcards.",
            pcis = "Digital literacy through simple number games."
        )
    )

    private fun curriculumGrade(grade: String): String = when {
        grade.trim().equals("PP1", ignoreCase = true) || grade.trim().equals("Pre-Primary 1", ignoreCase = true) -> "PP1"
        grade.trim().equals("PP2", ignoreCase = true) || grade.trim().equals("Pre-Primary 2", ignoreCase = true) -> "PP2"
        else -> grade.trim()
    }

    private fun curriculumSubject(grade: String, subject: String): String {
        if (!curriculumGrade(grade).startsWith("PP")) return subject
        return when (subject.trim()) {
            "Language Activities" -> "Language Activities"
            "Mathematical Activities", "Mathematics" -> "Mathematical Activities"
            "Environmental Activities" -> "Environmental Activities"
            "Creative Activities", "Psychomotor & Creative Activities", "Creative Arts" -> "Creative Arts"
            "Religious Education Activities", "Christian Religious Education" -> "Christian Religious Education"
            else -> subject
        }
    }

    private fun curriculumSubjectId(grade: String, subject: String): String? = when (curriculumGrade(grade)) {
        "PP1", "PP2" -> when (subject.trim()) {
            "Language Activities" -> "lang_pp"
            "Mathematical Activities", "Mathematics" -> "math_p"
            "Environmental Activities" -> "env_p"
            "Creative Activities", "Psychomotor & Creative Activities", "Creative Arts" -> "crt_p"
            "Religious Education Activities", "Christian Religious Education" -> "rel_p"
            else -> null
        }
        "Grade 1", "Grade 2", "Grade 3" -> when (subject.trim()) {
            "English" -> "eng_p"
            "Kiswahili" -> "kis_p"
            "Indigenous Language" -> "indig_p"
            "Mathematics" -> "math_p"
            "Environmental Activities" -> "env_p"
            "Religious Education" -> "rel_p"
            "Creative Activities", "Creative Arts & Movement" -> "crt_p"
            else -> null
        }
        "Grade 4", "Grade 5", "Grade 6" -> when (subject.trim()) {
            "English" -> "eng_p"
            "Kiswahili" -> "kis_p"
            "Mathematics" -> "math_p"
            "Science & Technology" -> "env_p"
            "Agriculture & Nutrition", "Agriculture" -> "agri"
            "Social Studies" -> "sost"
            "Religious Education" -> "rel_p"
            "Creative Arts", "Creative Arts & Movement" -> "crt_p"
            else -> null
        }
        "Grade 7", "Grade 8", "Grade 9" -> when (subject.trim()) {
            "English" -> "eng"
            "Kiswahili" -> "kis"
            "Mathematics" -> "math"
            "Integrated Science" -> "isci"
            "Social Studies" -> "sost"
            "Agriculture & Nutrition", "Agriculture" -> "agri"
            "Pre-Technical Studies" -> "ptech"
            "Creative Arts & Sports" -> "arts"
            "Religious Education" -> "reled"
            else -> null
        }
        else -> null
    }

    fun pathwayCategoryFor(subjectNameOrCode: String): String {
        val norm = subjectNameOrCode.trim().lowercase()
        return when {
            norm in setOf("math", "math_p", "math_pp", "isci", "ptech", "agri") ||
                "math" in norm || "science" in norm || "pre-tech" in norm || "agri" in norm -> "STEM"
            norm in setOf("arts", "crt_p", "psy_pp") ||
                "creative" in norm || "art" in norm || "sport" in norm -> "Arts & Sports Science"
            else -> "Social Sciences"
        }
    }

    fun remediationSuggestionsFor(grade: String, subjectName: String): List<String> {
        val items = curriculumFor(grade, subjectName)
        val fromKicd = items.flatMap { it.experiences }
            .map { it.trim().removePrefix("•").trim() }
            .filter { it.length in 15..160 }
            .distinct()
            .take(3)
        if (fromKicd.isNotEmpty()) return fromKicd
        return listOf(
            "Pair learner with a peer buddy for guided practice in $subjectName.",
            "Use concrete everyday objects at school and home to reinforce core skills.",
            "Give short oral check-ins and immediate encouraging feedback."
        )
    }

    fun curriculumFor(grade: String, subject: String): List<CurriculumItem> {
        val g = curriculumGrade(grade)
        val s = curriculumSubject(g, subject)
        val local = (curriculum + PrePrimaryCurriculum.items).filter { it.grade == g && it.subject == s }
        val subjectId = curriculumSubjectId(g, subject)
        val bundled = subjectId?.let { id ->
            KicdCurriculumBundle.items.filter { curriculumGrade(it.grade) == g && it.subject == id }
        }.orEmpty()
        val source = if (bundled.isNotEmpty()) bundled else local
        return source
            .filter { it.outcomes.isNotEmpty() && it.experiences.isNotEmpty() }
            .groupBy { "${it.strand.trim().lowercase()}::${it.subStrand.trim().lowercase()}" }
            .values
            .map { records ->
                records.maxWithOrNull(
                    compareBy<CurriculumItem> { it.outcomes.size + it.experiences.size }
                        .thenBy { it.kiq.length }
                ) ?: records.first()
            }
    }

    fun seedAttendance(): Map<String, AttendanceStatus> {
        val out = LinkedHashMap<String, AttendanceStatus>()
        val now = Calendar.getInstance()
        learnersByClass.forEach { (className, learners) ->
            learners.forEachIndexed { index, _ ->
                for (k in 1..28) {
                    val d = ElimuUtils.addDays(now, -k)
                    val dow = d.get(Calendar.DAY_OF_WEEK)
                    if (dow == Calendar.SUNDAY || dow == Calendar.SATURDAY) continue
                    val status = if ((index * 7 + k * 3) % 9 != 0) {
                        AttendanceStatus.PRESENT
                    } else {
                        AttendanceStatus.ABSENT
                    }
                    out[ElimuUtils.attKey(ElimuUtils.isoDate(d.time), className, "debug:$className:$index")] = status
                }
            }
        }
        return out
    }

    fun seedMarks(): Map<String, Int?> {
        val out = LinkedHashMap<String, Int?>()
        learnersByClass.forEach { (className, learners) ->
            val classSubjects = subjectsForClass(className)
            learners.forEachIndexed { index, _ ->
                classSubjects.forEachIndexed { subjIdx, subj ->
                    val score = 38 + ((index * 13 + subjIdx * 17 + className.length * 5) % 58)
                    out[ElimuUtils.markKey(className, "debug:$className:$index", subj.code)] = score
                }
            }
        }
        return out
    }

    fun seedSchemes(): List<SchemeEntry> {
        val out = mutableListOf<SchemeEntry>()
        var i = 0
        curriculum.forEach { r ->
            if (r.grade == "Grade 7" && r.subStrandNo.startsWith("1") && r.subStrandNo != "1.4") {
                i++
                out.add(
                    SchemeEntry(
                        id = "seed_sch_$i",
                        className = "Grade 7 Eta",
                        subject = "Agriculture & Nutrition",
                        week = "Week $i",
                        weekNum = i,
                        lesson = "",
                        strand = "${r.strandNo} ${r.strand}",
                        subStrand = "${r.subStrandNo} ${r.subStrand}",
                        outcomes = r.outcomes.mapIndexed { j, x -> "${('a' + j)}) $x" }.joinToString("\n"),
                        experiences = r.experiences.joinToString("\n") { "\u2022 $it" },
                        kiq = r.kiq,
                        resources = "",
                        assessment = "",
                        curriculumId = r.id
                    )
                )
            }
        }
        return out
    }
}
