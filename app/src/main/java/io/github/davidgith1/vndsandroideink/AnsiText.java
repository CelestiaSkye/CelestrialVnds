package io.github.davidgith1.vndsandroideink;

import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts ANSI SGR markup in novel text to Android spans, never changes saved script text. */
final class AnsiText {
    private static final Pattern SGR = Pattern.compile("(?:" + Pattern.quote("\u001b") + "|"
            + Pattern.quote("\\x1b") + "|" + Pattern.quote("\\x1B") + "|"
            + Pattern.quote("\\u001b") + "|" + Pattern.quote("\\u001B") + ")\\[([0-9;]*)m");
    // Readable equivalents of the ANSI palette on the Thor's black background.
    private static final int[] COLORS = {0xffa0a0a0,0xffff7777,0xff83d98c,0xfff4d66f,
            0xff83aaff,0xffe6a1f2,0xff78dce8,0xffeeeeee,0xffb8b8b8,0xffff9999,
            0xffa6f5ab,0xffffe894,0xffa5c2ff,0xfff0bcff,0xffa3f3fa,0xffffffff};
    private AnsiText() {}

    static CharSequence render(String text, boolean baseBold) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        append(out, text, baseBold);
        return out;
    }

    static void append(SpannableStringBuilder out, String text, boolean baseBold) {
        Matcher matcher = SGR.matcher(text);
        boolean bold = false, italic = false, underline = false;
        Integer color = null;
        int last = 0;
        while (matcher.find()) {
            addRun(out, text.substring(last, matcher.start()), baseBold || bold, italic, underline, color);
            String[] codes = matcher.group(1).split(";", -1);
            for (int i = 0; i < codes.length; i++) {
                int code = number(codes[i]);
                if (code == 0) { bold = italic = underline = false; color = null; }
                else if (code == 1) bold = true;
                else if (code == 3) italic = true;
                else if (code == 4) underline = true;
                else if (code == 22) bold = false;
                else if (code == 23) italic = false;
                else if (code == 24) underline = false;
                else if (code == 39) color = null;
                else if (code >= 30 && code <= 37) color = COLORS[code - 30];
                else if (code >= 90 && code <= 97) color = COLORS[8 + code - 90];
                else if ((code == 38 || code == 48 || code == 58) && i + 1 < codes.length) {
                    // Consume extended color parameters as a group; ignore background/underline colors.
                    int mode = number(codes[++i]);
                    if (mode == 5 && i + 1 < codes.length) {
                        int n = number(codes[++i]);
                        if (code == 38 && n >= 0 && n <= 255) color = indexed(n);
                    } else if (mode == 2 && i + 3 < codes.length) {
                        int r = number(codes[++i]), g = number(codes[++i]), b = number(codes[++i]);
                        if (code == 38 && r >= 0 && r <= 255 && g >= 0 && g <= 255 && b >= 0 && b <= 255)
                            color = readable(r,g,b);
                    } else { break; }
                }
            }
            last = matcher.end();
        }
        addRun(out, text.substring(last), baseBold || bold, italic, underline, color);
    }
    private static int number(String s) {
        try { return s.isEmpty() ? 0 : Integer.parseInt(s); }
        catch (NumberFormatException e) { return -1; }
    }
    private static int indexed(int n) {
        if (n < 16) return COLORS[n];
        if (n >= 232) { int v = 8 + (n-232)*10; return readable(v,v,v); }
        int[] steps = {0,95,135,175,215,255};
        int v = n-16;
        return readable(steps[v/36],steps[(v/6)%6],steps[v%6]);
    }
    private static int readable(int r,int g,int b) {
        // Lift very dark custom colors so the dialogue remains legible on black.
        while ((r*299+g*587+b*114)/1000 < 125) {
            r += (255-r+3)/4; g += (255-g+3)/4; b += (255-b+3)/4;
        }
        return 0xff000000 | (r<<16) | (g<<8) | b;
    }
    private static void addRun(SpannableStringBuilder out, String text, boolean bold,
                               boolean italic, boolean underline, Integer color) {
        if (text.isEmpty()) return;
        int start = out.length();
        out.append(text);
        int end = out.length(), flags = Spannable.SPAN_EXCLUSIVE_EXCLUSIVE;
        if (bold || italic) out.setSpan(new StyleSpan((bold ? Typeface.BOLD : 0) | (italic ? Typeface.ITALIC : 0)),start,end,flags);
        if (underline) out.setSpan(new UnderlineSpan(),start,end,flags);
        if (color != null) out.setSpan(new ForegroundColorSpan(color),start,end,flags);
    }
}
