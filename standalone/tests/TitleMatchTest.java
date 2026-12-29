import com.android.launcher3.TitleMatch;
import java.util.Locale;

public class TitleMatchTest {
    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("tr"));
        for (String label : new String[] {"Calculator", "Settings", "WhatsApp", "Maps", "Camera",
                "Messages", "Clock", "Calendar", "Téléphone", "Камера", "電卓", "ملاحظات"}) {
            for (int start = 0; start < label.length(); start++) {
                for (int end = start + 1; end <= label.length(); end++) {
                    String piece = label.substring(start, end).toUpperCase(Locale.ROOT);
                    assert TitleMatch.contains(label, TitleMatch.normalize(piece)) : label + " " + piece;
                }
            }
        }
        for (String q : new String[] {"Gpt", "gPT", "  GPT ", "atG", "ChatGPT"}) {
            assert TitleMatch.contains("ChatGPT", TitleMatch.normalize(q)) : q;
        }
        assert TitleMatch.contains("INSIDE", TitleMatch.normalize("side"));
        assert !TitleMatch.contains("Chat", TitleMatch.normalize("Gpt"));
    }
}
