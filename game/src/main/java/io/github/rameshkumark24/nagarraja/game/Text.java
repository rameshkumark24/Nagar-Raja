package io.github.rameshkumark24.nagarraja.game;

import io.github.rameshkumark24.nagarraja.rules.Space;
import java.util.Locale;

/**
 * Every word the player sees, in English, Tamil and Hindi. Tamil and Hindi verbs change with the person, so messages
 * there use a "name: what happened" form that fits everyone. A native reader checks them in M3.
 */
enum Text {
    PLAY("Play", "விளையாடு", "खेलें"),
    PLAY_SUB("You against a bot", "பாட்டுக்கு எதிராக நீங்கள்", "बॉट के साथ"),
    TWO_PLAYERS("2 players", "2 பேர்", "2 खिलाड़ी"),
    TWO_PLAYERS_SUB("Share one phone", "ஒரே போனில்", "एक ही फ़ोन पर"),
    CONTINUE("Continue", "தொடரவும்", "जारी रखें"),
    CONTINUE_SUB("Round {0} · {1} min left · {2}", "சுற்று {0} · {1} நிமிடம் மீதம் · {2}",
            "राउंड {0} · {1} मिनट बाकी · {2}"),
    CONTINUE_RESULT("See who won", "வென்றது யார்?", "देखें कौन जीता"),
    PROMISE("Close it any time. Your game stays.",
            "எப்போது வேண்டுமானாலும் மூடுங்கள். உங்கள் விளையாட்டு அப்படியே இருக்கும்.",
            "खेल कभी भी बंद करें। आपका खेल वहीं मिलेगा।"),
    TITLE("Nagar Raja", "நகர் ராஜா", "नगर राजा"),

    YOU("You", "நீங்கள்", "आप"),
    BOT("Bot", "பாட்", "बॉट"),
    PLAYER("Player {0}", "வீரர் {0}", "खिलाड़ी {0}"),
    YOUR_TURN("Your turn", "உங்கள் முறை", "आपकी बारी"),
    TURN_OF("{0}: your turn", "{0}: உங்கள் முறை", "{0}: आपकी बारी"),
    BOT_TURN("Bot's turn", "பாட்டின் முறை", "बॉट की बारी"),

    ROLL("Roll", "உருட்டு", "पासा फेंकें"),
    ROLL_FOR_DOUBLE("Roll for a double", "இரட்டைக்கு உருட்டு", "डबल के लिए फेंकें"),
    PAY_FINE("Pay {0} fine", "அபராதம் {0}", "जुर्माना {0}"),
    BUY("Buy", "வாங்கு", "खरीदें"),
    SKIP("Skip", "வேண்டாம்", "छोड़ें"),
    FREE("Free", "இலவசம்", "मुफ़्त"),
    PASS("Pass the phone to {0}", "போனைக் கொடுங்கள்: {0}", "फ़ोन दें: {0}"),
    SEE_RESULT("See who won", "வென்றது யார்?", "देखें कौन जीता"),
    PRICE("Price {0}", "விலை {0}", "कीमत {0}"),
    RENT("Rent {0}", "வாடகை {0}", "किराया {0}"),

    SAVED("Saved ✓", "சேமித்தது ✓", "सेव हो गया ✓"),
    NOT_SAVED("Not saved! Is the phone full?", "சேமிக்க முடியவில்லை! போனில் இடம் உள்ளதா?",
            "सेव नहीं हुआ! क्या फ़ोन में जगह है?"),
    FINAL_ROUND("Final round", "கடைசிச் சுற்று", "आखिरी राउंड"),
    TIME_UP("Time is up! Finish this round.", "நேரம் முடிந்தது! இந்தச் சுற்றை முடியுங்கள்.",
            "समय पूरा! यह राउंड पूरा करें।"),

    TIP("Phone ringing? Just close the game. You'll come back to this exact turn.",
            "போன் வருகிறதா? விளையாட்டை மூடிவிடுங்கள். இதே இடத்திலிருந்து தொடரலாம்.",
            "फ़ोन आया? खेल बंद कर दें। आप यहीं से फिर शुरू करेंगे।"),

    PAUSED("Paused", "இடைநிறுத்தம்", "खेल रुका है"),
    PAUSED_SUB("Your game is saved.", "உங்கள் விளையாட்டு சேமிக்கப்பட்டது.", "आपका खेल सेव है।"),
    RESUME("Resume", "தொடரவும்", "जारी रखें"),
    HOME("Home", "முகப்பு", "होम"),
    NEW_GAME_QUESTION("Start a new game?", "புதிய விளையாட்டைத் தொடங்கலாமா?", "नया खेल शुरू करें?"),
    NEW_GAME_WARNING("Your saved game will be deleted.", "சேமித்த விளையாட்டு நீக்கப்படும்.",
            "आपका सेव किया हुआ खेल हट जाएगा।"),
    START_NEW("Start new game", "புதிய விளையாட்டு", "नया खेल"),
    GO_BACK("Go back", "திரும்பு", "वापस"),
    OK("OK", "சரி", "ठीक है"),

    WINNER("{0} won!", "வெற்றி: {0}", "विजेता: {0}"),
    TIE("It's a tie!", "சமநிலை!", "बराबरी!"),
    BANKRUPT("Bankrupt", "திவால்", "दिवालिया"),
    PLAY_AGAIN("Play again", "மீண்டும் விளையாடு", "फिर से खेलें"),

    EVENT_BOUGHT("{0} bought {1} for {2}", "{0}: {1} வாங்கப்பட்டது ({2})", "{0}: {1} खरीदा ({2})"),
    EVENT_SKIPPED("{0} skipped {1}", "{0}: {1} வேண்டாம்", "{0}: {1} छोड़ा"),
    EVENT_CANNOT_AFFORD("{0}: not enough cash for {1}", "{0}: {1} வாங்கப் பணம் போதாது",
            "{0}: {1} के लिए पैसे कम हैं"),
    EVENT_RENT("{0} paid {1} rent to {2}", "{0} → {2}: வாடகை {1}", "{0} → {2}: किराया {1}"),
    EVENT_FEE("{0} paid {1} for {2}", "{0}: {2} {1}", "{0}: {2} {1}"),
    EVENT_START("{0} passed Start: +{1}", "{0}: தொடக்கம் +{1}", "{0}: शुरू +{1}"),
    EVENT_JAIL("{0}: go to jail", "{0}: சிறைக்கு", "{0}: जेल"),
    EVENT_STAY("{0}: still in jail. Tries left: {1}", "{0}: சிறையில். மீதி வாய்ப்பு: {1}",
            "{0}: जेल में। बाकी मौके: {1}"),
    EVENT_FREE("{0}: out of jail", "{0}: சிறையிலிருந்து விடுதலை", "{0}: जेल से बाहर"),
    EVENT_FINE("{0} paid the {1} fine", "{0}: அபராதம் {1}", "{0}: जुर्माना {1}"),
    EVENT_DOUBLE("Double! {0}: roll again", "இரட்டை! {0}: மீண்டும் உருட்டு", "डबल! {0}: फिर से फेंकें"),
    EVENT_BANKRUPT("{0}: bankrupt", "{0}: திவால்", "{0}: दिवालिया"),
    EVENT_KISMAT("Kismat: nothing happens yet", "கிஸ்மத்: இப்போது ஒன்றுமில்லை", "किस्मत: अभी कुछ नहीं"),
    EVENT_REST("{0}: tea break", "{0}: டீ இடைவேளை", "{0}: चाय का ब्रेक"),
    EVENT_VISIT("{0}: just visiting jail", "{0}: சிறையைப் பார்வையிடல்", "{0}: जेल की सैर"),

    MESSAGE_RESTORED("The last save was damaged, so this game is a turn or two back.",
            "கடைசிச் சேமிப்பு சேதமடைந்தது. விளையாட்டு ஓரிரு முறை பின்னால் உள்ளது.",
            "आखिरी सेव खराब था, इसलिए खेल एक-दो बारी पीछे है।"),
    MESSAGE_DAMAGED("The saved game could not be read. Sorry! Please start a new one.",
            "சேமித்த விளையாட்டைப் படிக்க முடியவில்லை. மன்னிக்கவும்! புதிதாகத் தொடங்குங்கள்.",
            "सेव किया हुआ खेल नहीं खुला। माफ़ कीजिए! नया खेल शुरू करें।"),
    MESSAGE_NEWER("A newer version of the app saved this game. Update the app to open it.",
            "இந்த விளையாட்டை ஆப்பின் புதிய பதிப்பு சேமித்தது. திறக்க ஆப்பைப் புதுப்பியுங்கள்.",
            "यह खेल ऐप के नए वर्शन ने सेव किया है। खोलने के लिए ऐप अपडेट करें।"),

    PLACE_START("Start", "தொடக்கம்", "शुरू"),
    PLACE_MADURAI("Madurai", "மதுரை", "मदुरै"),
    PLACE_KISMAT("Kismat", "கிஸ்மத்", "किस्मत"),
    PLACE_PATNA("Patna", "பாட்னா", "पटना"),
    PLACE_BUS_STAND("Bus stand", "பஸ் நிலையம்", "बस अड्डा"),
    PLACE_BHOPAL("Bhopal", "போபால்", "भोपाल"),
    PLACE_KOCHI("Kochi", "கொச்சி", "कोच्चि"),
    PLACE_JAIL("Jail", "சிறை", "जेल"),
    PLACE_LUCKNOW("Lucknow", "லக்னோ", "लखनऊ"),
    PLACE_TOLL("Toll", "சுங்கம்", "टोल"),
    PLACE_INDORE("Indore", "இந்தோர்", "इंदौर"),
    PLACE_SURAT("Surat", "சூரத்", "सूरत"),
    PLACE_JAIPUR("Jaipur", "ஜெய்ப்பூர்", "जयपुर"),
    PLACE_CHAI_STALL("Chai stall", "டீ கடை", "चाय की दुकान"),
    PLACE_AHMEDABAD("Ahmedabad", "அகமதாபாத்", "अहमदाबाद"),
    PLACE_RAILWAY("Railway", "ரயில்வே", "रेलवे"),
    PLACE_PUNE("Pune", "புனே", "पुणे"),
    PLACE_KOLKATA("Kolkata", "கொல்கத்தா", "कोलकाता"),
    PLACE_HYDERABAD("Hyderabad", "ஹைதராபாத்", "हैदराबाद"),
    PLACE_POLICE("Police", "போலீஸ்", "पुलिस"),
    PLACE_CHENNAI("Chennai", "சென்னை", "चेन्नई"),
    PLACE_AIRPORT("Airport", "விமான நிலையம்", "हवाई अड्डा"),
    PLACE_BENGALURU("Bengaluru", "பெங்களூரு", "बेंगलुरु"),
    PLACE_POWER_BILL("Power bill", "மின் கட்டணம்", "बिजली बिल"),
    PLACE_DELHI("Delhi", "டெல்லி", "दिल्ली"),
    PLACE_MUMBAI("Mumbai", "மும்பை", "मुंबई");

    private final String[] words;

    Text(String english, String tamil, String hindi) {
        this.words = new String[] {english, tamil, hindi};
    }

    /** The words in one language, with {0}, {1}, {2} filled in. */
    String in(Language language, Object... values) {
        String text = words[language.ordinal()];
        for (int i = 0; i < values.length; i++) {
            text = text.replace("{" + i + "}", String.valueOf(values[i]));
        }
        return text;
    }

    static Text place(Space space) {
        return valueOf("PLACE_" + space.id().toUpperCase(Locale.ROOT));
    }
}
