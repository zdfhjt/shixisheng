package com.example.shixiseng;

import org.apache.fontbox.ttf.CmapSubtable;
import org.apache.fontbox.ttf.CmapTable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HtmlAnalyzerTool {
    private static final String FONT_LIST = "  0123456789一师X会四计财场DHLPT聘招工d周|端p年hx设程二五天tCG前KO网SWcgkosw广市月个BF告NRVZ作bfjnrvz三互生人政AJEI件M行QUYaeim软qU银y联";

    public static void main(String[] args) throws Exception {
        File outFile = new File("e:\\java-code\\db\\shixiseng-analyzer\\analysis_result.txt");
        PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(outFile), "UTF-8"), true);

        pw.println("========== DETAIL PAGE ANALYSIS ==========");
        analyzeDetailPage(pw);

        pw.println("\n\n========== LIST PAGE ANALYSIS ==========");
        analyzeListPage(pw);

        pw.close();
        System.out.println("DONE - output to " + outFile.getAbsolutePath());
    }

    private static void analyzeDetailPage(PrintWriter pw) {
        String url = "https://www.shixiseng.com/intern/inn_4zcwvw7ywjyj";
        pw.println("URL: " + url);

        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .timeout(30000)
                    .get();

            String html = doc.html();
            pw.println("Page length: " + html.length());

            Map<Character, Character> fontMap = buildFontMap(html);
            pw.println("Font map size: " + fontMap.size());
            if (!fontMap.isEmpty()) {
                pw.println("Font map sample (first 20):");
                int count = 0;
                for (Map.Entry<Character, Character> e : fontMap.entrySet()) {
                    pw.println("  U+" + Integer.toHexString(e.getKey()) + " -> " + e.getValue());
                    count++;
                    if (count >= 20) break;
                }
            }

            pw.println("\n--- .com-class (industry) ---");
            Element comClass = doc.selectFirst(".com-class");
            if (comClass != null) {
                String rawText = comClass.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                pw.println("FOUND! raw='" + rawText + "', decoded='" + decoded + "'");
                pw.println("Full HTML: " + comClass.outerHtml());
            } else {
                pw.println("NOT FOUND with .com-class");
            }

            pw.println("\n--- .com-num (scale) ---");
            Element comNum = doc.selectFirst(".com-num");
            if (comNum != null) {
                String rawText = comNum.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                pw.println("FOUND! raw='" + rawText + "', decoded='" + decoded + "'");
                pw.println("Full HTML: " + comNum.outerHtml());
            } else {
                pw.println("NOT FOUND with .com-num");
            }

            pw.println("\n--- .com-financing (stage) ---");
            Element comFin = doc.selectFirst(".com-financing");
            if (comFin != null) {
                String rawText = comFin.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                pw.println("FOUND! raw='" + rawText + "', decoded='" + decoded + "'");
                pw.println("Full HTML: " + comFin.outerHtml());
            } else {
                pw.println("NOT FOUND with .com-financing");
            }

            pw.println("\n--- .com-detail ---");
            Element comDetail = doc.selectFirst(".com-detail");
            if (comDetail != null) {
                pw.println("FOUND!");
                pw.println("Full HTML: " + comDetail.outerHtml());
            } else {
                pw.println("NOT FOUND");
            }

            pw.println("\n--- .com_intro ---");
            Element comIntro = doc.selectFirst(".com_intro");
            if (comIntro != null) {
                pw.println("FOUND!");
                pw.println("Full HTML: " + comIntro.outerHtml());
            } else {
                pw.println("NOT FOUND");
            }

            pw.println("\n--- ALL elements with 'com' in class ---");
            Elements comElems = doc.select("[class*=com]");
            for (Element elem : comElems) {
                String rawText = elem.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                if (decoded.length() < 100) {
                    pw.println("  <" + elem.tagName() + " class=\"" + elem.className() + "\"> raw='" + rawText + "' decoded='" + decoded + "'");
                }
            }

            pw.println("\n--- Elements with 'cutom_font' class ---");
            Elements cutomFonts = doc.select(".cutom_font");
            pw.println("Found " + cutomFonts.size() + " .cutom_font elements");
            for (Element elem : cutomFonts) {
                String rawText = elem.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                pw.println("  class='" + elem.className() + "' raw='" + rawText + "' decoded='" + decoded + "'");
            }

            pw.println("\n--- ALL elements with '/' in text (potential industry) ---");
            Elements textElems = doc.select("span, div, p, a");
            int count = 0;
            for (Element elem : textElems) {
                String rawText = elem.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                if (decoded.contains("/") && decoded.length() < 40 && decoded.length() > 2 && !decoded.contains("http")) {
                    pw.println("  <" + elem.tagName() + " class=\"" + elem.className() + "\"> decoded='" + decoded + "'");
                    count++;
                    if (count > 20) break;
                }
            }

            pw.println("\n--- ALL elements with '人' in text (potential scale) ---");
            count = 0;
            for (Element elem : textElems) {
                String rawText = elem.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                if (decoded.contains("人") && decoded.length() < 40) {
                    pw.println("  <" + elem.tagName() + " class=\"" + elem.className() + "\"> decoded='" + decoded + "'");
                    count++;
                    if (count > 20) break;
                }
            }

            pw.println("\n--- Script tags with __NUXT__ ---");
            Elements scripts = doc.select("script");
            for (Element script : scripts) {
                String content = script.html();
                if (content.contains("__NUXT__") || content.contains("__INITIAL_STATE__")) {
                    pw.println("Found data script, length: " + content.length());
                    String decoded = decodeFull(content, fontMap);
                    int idx = decoded.indexOf("com_class");
                    if (idx >= 0) {
                        pw.println("Found 'com_class' at index " + idx);
                        pw.println("Context: " + decoded.substring(Math.max(0, idx - 50), Math.min(decoded.length(), idx + 200)));
                    }
                    idx = decoded.indexOf("com_num");
                    if (idx >= 0) {
                        pw.println("Found 'com_num' at index " + idx);
                        pw.println("Context: " + decoded.substring(Math.max(0, idx - 50), Math.min(decoded.length(), idx + 200)));
                    }
                    idx = decoded.indexOf("industry");
                    if (idx >= 0) {
                        pw.println("Found 'industry' at index " + idx);
                        pw.println("Context: " + decoded.substring(Math.max(0, idx - 50), Math.min(decoded.length(), idx + 200)));
                    }
                    idx = decoded.indexOf("scale");
                    if (idx >= 0) {
                        pw.println("Found 'scale' at index " + idx);
                        pw.println("Context: " + decoded.substring(Math.max(0, idx - 50), Math.min(decoded.length(), idx + 200)));
                    }
                }
            }

        } catch (Exception e) {
            pw.println("ERROR: " + e.getMessage());
            e.printStackTrace(pw);
        }
    }

    private static void analyzeListPage(PrintWriter pw) {
        String url = "https://www.shixiseng.com/interns?page=1";
        pw.println("URL: " + url);

        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .timeout(30000)
                    .get();

            String html = doc.html();
            pw.println("Page length: " + html.length());

            Map<Character, Character> fontMap = buildFontMap(html);
            pw.println("Font map size: " + fontMap.size());

            Elements cards = doc.select(".intern-wrap.intern-item");
            pw.println("Cards found: " + cards.size());

            if (cards.size() > 0) {
                Element first = cards.first();
                pw.println("\n--- FIRST CARD: company section ---");
                Element company = first.selectFirst(".f-r.intern-detail__company");
                if (company != null) {
                    pw.println("Found .f-r.intern-detail__company");
                    pw.println(company.outerHtml());
                } else {
                    pw.println("NOT found .f-r.intern-detail__company");
                }

                pw.println("\n--- FIRST CARD: .com-class ---");
                Element comClass = first.selectFirst(".com-class");
                if (comClass != null) {
                    String rawText = comClass.text().trim();
                    String decoded = decodeFull(rawText, fontMap);
                    pw.println("FOUND! raw='" + rawText + "', decoded='" + decoded + "'");
                } else {
                    pw.println("NOT FOUND");
                }

                pw.println("\n--- FIRST CARD: .com-num ---");
                Element comNum = first.selectFirst(".com-num");
                if (comNum != null) {
                    String rawText = comNum.text().trim();
                    String decoded = decodeFull(rawText, fontMap);
                    pw.println("FOUND! raw='" + rawText + "', decoded='" + decoded + "'");
                } else {
                    pw.println("NOT FOUND");
                }

                pw.println("\n--- FIRST CARD: ALL elements with 'com' in class ---");
                Elements comElems = first.select("[class*=com]");
                for (Element elem : comElems) {
                    String rawText = elem.text().trim();
                    String decoded = decodeFull(rawText, fontMap);
                    pw.println("  <" + elem.tagName() + " class=\"" + elem.className() + "\"> raw='" + rawText + "' decoded='" + decoded + "'");
                }

                pw.println("\n--- FIRST CARD: ALL text content (decoded) ---");
                String cardText = decodeFull(first.text().trim(), fontMap);
                pw.println(cardText);
            }

        } catch (Exception e) {
            pw.println("ERROR: " + e.getMessage());
            e.printStackTrace(pw);
        }
    }

    private static Map<Character, Character> buildFontMap(String html) {
        Map<Character, Character> fontMap = new HashMap<>();
        String base64Str = extractBase64Font(html);
        if (base64Str == null) {
            return fontMap;
        }
        try {
            byte[] fontData = java.util.Base64.getDecoder().decode(base64Str);
            fontMap = parseFontByGlyphOrder(fontData);
        } catch (Exception e) {
            // ignore
        }
        return fontMap;
    }

    private static String extractBase64Font(String html) {
        Pattern pattern1 = Pattern.compile("@font-face\\s*\\{[^}]*font-family[^}]*myFont[^}]*src:\\s*url\\(data:[^;]+;base64,([A-Za-z0-9+/=]{1000,})\\)", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher matcher1 = pattern1.matcher(html);
        if (matcher1.find()) return matcher1.group(1);

        Pattern pattern2 = Pattern.compile("@font-face\\s*\\{[^}]*base64,([A-Za-z0-9+/=]{1000,})", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher matcher2 = pattern2.matcher(html);
        if (matcher2.find()) return matcher2.group(1);

        Pattern pattern3 = Pattern.compile("base64,([A-Za-z0-9+/=]{1000,})");
        Matcher matcher3 = pattern3.matcher(html);
        if (matcher3.find()) return matcher3.group(1);

        return null;
    }

    private static Map<Character, Character> parseFontByGlyphOrder(byte[] fontData) {
        Map<Character, Character> fontMap = new HashMap<>();
        try (ByteArrayInputStream is = new ByteArrayInputStream(fontData)) {
            TTFParser parser = new TTFParser();
            TrueTypeFont ttf = parser.parse(is);
            CmapTable cmapTable = ttf.getCmap();
            if (cmapTable == null) { ttf.close(); return fontMap; }

            CmapSubtable bestCmap = null;
            for (CmapSubtable subtable : cmapTable.getCmaps()) {
                if (subtable.getPlatformId() == 3 && subtable.getPlatformEncodingId() == 1) {
                    bestCmap = subtable;
                    break;
                }
            }
            if (bestCmap == null) {
                for (CmapSubtable subtable : cmapTable.getCmaps()) {
                    if (subtable.getPlatformId() == 0) { bestCmap = subtable; break; }
                }
            }
            if (bestCmap == null && cmapTable.getCmaps().length > 0) {
                bestCmap = cmapTable.getCmaps()[0];
            }
            if (bestCmap == null) { ttf.close(); return fontMap; }

            for (int code = 0xE000; code <= 0xF8FF; code++) {
                try {
                    int glyphId = bestCmap.getGlyphId(code);
                    if (glyphId > 0 && glyphId >= 2 && (glyphId - 2) < FONT_LIST.length()) {
                        char realChar = FONT_LIST.charAt(glyphId - 2);
                        fontMap.put((char) code, realChar);
                    }
                } catch (Exception e) { /* skip */ }
            }
            ttf.close();
        } catch (Exception e) {
            // ignore
        }
        return fontMap;
    }

    private static String decodeFull(String text, Map<Character, Character> fontMap) {
        if (text == null || text.isEmpty()) return text;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0xE000 && c <= 0xF8FF) {
                Character decoded = fontMap.get(c);
                sb.append(decoded != null ? decoded : c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
