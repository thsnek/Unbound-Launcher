package com.android.launcher3.settings;

import java.util.List;

/** Host assertions for ReleaseNotesParser. */
public final class ReleaseNotesTest {
    public static void main(String[] args) {
        String rawV010 = "# Unbound 0.1.0 · First public beta\n\n"
                + "Intro paragraph with **bold** and [GitHub](https://github.com/thsnek/android_packages_apps_Trebuchet).\n\n"
                + "## New features\n\n"
                + "- Customize the **grid** and `dock`.\n"
                + "- Check GitHub Releases.\n\n"
                + "## Bug fixes\n\n"
                + "- Fixed search.\n\n"
                + "## Upgrading from a private build\n\n"
                + "Private build migration note should not appear.\n\n"
                + "## Verification\n\n"
                + "Tested on an emulator.\n\n"
                + "APK SHA-256\n\n"
                + "`d14cf414ad397f26a0e2aa65da6e1c2bea862ca14465a16c8f72eacde16f350c`\n";

        ReleaseNotesDoc doc = ReleaseNotesParser.INSTANCE.parse(rawV010);
        assert doc.getHeadline().equals("Unbound 0.1.0 · First public beta") : doc.getHeadline();
        assert doc.getIntro().size() == 1 : doc.getIntro();
        assert doc.getSections().size() == 2 : doc.getSections();
        assert doc.getSections().get(0).getTitle().equals("New features");
        assert doc.getSections().get(1).getTitle().equals("Bug fixes");

        // Ensure technical / migration / hash sections are excluded
        for (ReleaseSection s : doc.getSections()) {
            String lower = s.getTitle().toLowerCase();
            assert !lower.contains("verification") : s.getTitle();
            assert !lower.contains("private build") : s.getTitle();
            for (ReleaseBlock b : s.getBlocks()) {
                assert !b.getText().contains("d14cf414ad397f26") : b.getText();
            }
        }

        // Inline markdown stripping & spans
        ParsedInline inline = ReleaseNotesParser.INSTANCE.parseInline(
                "Use **bold**, *italic*, `code`, and [Link](https://example.com).");
        assert inline.getText().equals("Use bold, italic, code, and Link.") : inline.getText();
        List<InlineSpan> spans = inline.getSpans();
        assert spans.size() == 4 : spans.size();
        assert spans.get(0).getStyle() == InlineStyle.BOLD;
        assert spans.get(1).getStyle() == InlineStyle.ITALIC;
        assert spans.get(2).getStyle() == InlineStyle.CODE;
        assert spans.get(3).getStyle() == InlineStyle.LINK;
        assert "https://example.com".equals(spans.get(3).getUrl());

        // Scoped block & older history exclusion
        String scoped = "<!-- user-notes-start -->\n# Unbound 0.1.1\n\n## Improvements\n\n- Faster icons.\n<!-- user-notes-end -->\n\n---\n\n# Unbound 0.1.0\n\n## New features\n\n- Old item.\n";
        ReleaseNotesDoc scopedDoc = ReleaseNotesParser.INSTANCE.parse(scoped);
        assert scopedDoc.getHeadline().equals("Unbound 0.1.1");
        assert scopedDoc.getSections().size() == 1;
        assert scopedDoc.getSections().get(0).getBlocks().size() == 1;
        assert scopedDoc.getSections().get(0).getBlocks().get(0).getText().equals("Faster icons.");

        // Empty / null handling
        assert ReleaseNotesParser.INSTANCE.parse(null).isEmpty();
        assert ReleaseNotesParser.INSTANCE.parse("   \n  ").isEmpty();
    }
}
