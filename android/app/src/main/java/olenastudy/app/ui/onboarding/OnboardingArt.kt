package olenastudy.app.ui.onboarding

import olenastudy.app.R

/** Arte do onboarding exportada da web por scripts/android/export-onboarding-art.cjs (referências explícitas, para o R8 não removê-las). */
internal object OnboardingArt {
    /** Ícone do sprite "journey" do site pelo nome que a web usa (por exemplo "school", "clock-5", "year-1"). */
    fun icon(name: String): Int =
        when (name) {
            "school" -> R.drawable.art_onb_school
            "book" -> R.drawable.art_onb_book
            "graduate" -> R.drawable.art_onb_graduate
            "compass" -> R.drawable.art_onb_compass
            "teacher" -> R.drawable.art_onb_teacher
            "chat" -> R.drawable.art_onb_chat
            "grammar" -> R.drawable.art_onb_grammar
            "calculator" -> R.drawable.art_onb_calculator
            "chemistry" -> R.drawable.art_onb_chemistry
            "biology" -> R.drawable.art_onb_biology
            "science" -> R.drawable.art_onb_science
            "globe" -> R.drawable.art_onb_globe
            "art" -> R.drawable.art_onb_art
            "code" -> R.drawable.art_onb_code
            "languages" -> R.drawable.art_onb_languages
            "pause" -> R.drawable.art_onb_pause
            "calendar" -> R.drawable.art_onb_calendar
            "exam" -> R.drawable.art_onb_exam
            "bulb" -> R.drawable.art_onb_bulb
            "group" -> R.drawable.art_onb_group
            "visual" -> R.drawable.art_onb_visual
            "audio" -> R.drawable.art_onb_audio
            "writing" -> R.drawable.art_onb_writing
            "practice" -> R.drawable.art_onb_practice
            "steps" -> R.drawable.art_onb_steps
            "overview" -> R.drawable.art_onb_overview
            "focus" -> R.drawable.art_onb_focus
            "breaks" -> R.drawable.art_onb_breaks
            "python" -> R.drawable.art_onb_python
            "javascript" -> R.drawable.art_onb_javascript
            "code-pair" -> R.drawable.art_onb_code_pair
            "later" -> R.drawable.art_onb_later
            "clock-5" -> R.drawable.art_onb_clock_5
            "clock-15" -> R.drawable.art_onb_clock_15
            "clock-30" -> R.drawable.art_onb_clock_30
            "flag-jp" -> R.drawable.art_onb_flag_jp
            "flag-cn" -> R.drawable.art_onb_flag_cn
            "flag-us" -> R.drawable.art_onb_flag_us
            "flag-br" -> R.drawable.art_onb_flag_br
            "flag-es" -> R.drawable.art_onb_flag_es
            "year-6" -> R.drawable.art_onb_year_6
            "year-7" -> R.drawable.art_onb_year_7
            "year-8" -> R.drawable.art_onb_year_8
            "year-9" -> R.drawable.art_onb_year_9
            "year-1" -> R.drawable.art_onb_year_1
            "year-2" -> R.drawable.art_onb_year_2
            "year-3" -> R.drawable.art_onb_year_3
            else -> R.drawable.art_onb_compass
        }
}
