package com.example.shixiseng;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class FontTest {
    public static void main(String[] args) throws Exception {
        PrintWriter out = new PrintWriter(new FileWriter("e:\\java-code\\db\\shixiseng-analyzer\\html-analysis.txt"));

        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            out.println("=== Fetching page HTML ===");
            HttpRequest pageRequest = HttpRequest.newBuilder()
                    .uri(URI.create("https://www.shixiseng.com/interns?page=1"))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                    .header("Referer", "https://www.shixiseng.com/")
                    .build();

            HttpResponse<String> pageResponse = client.send(pageRequest, HttpResponse.BodyHandlers.ofString());
            String html = pageResponse.body();
            out.println("HTML length: " + html.length());

            out.println("\n=== Font-face analysis ===");
            java.util.regex.Pattern base64Pattern = java.util.regex.Pattern.compile(
                    "base64,([A-Za-z0-9+/=]{100,})");
            java.util.regex.Matcher base64Matcher = base64Pattern.matcher(html);
            if (base64Matcher.find()) {
                out.println("Found base64 font data, length: " + base64Matcher.group(1).length());
            } else {
                out.println("No base64 font data found");
            }

            int fontFaceIdx = html.indexOf("@font-face");
            if (fontFaceIdx != -1) {
                int end = Math.min(html.length(), fontFaceIdx + 500);
                out.println("Font-face context: " + html.substring(fontFaceIdx, end));
            }

            Document doc = Jsoup.parse(html);

            out.println("\n=== Trying various selectors ===");

            String[] selectors = {
                    ".intern-item",
                    ".position-item",
                    ".intern-wrap",
                    ".list-item",
                    ".job-item",
                    ".intern-item-l",
                    ".intern-detail",
                    ".f-l",
                    "div[class*=intern]",
                    "div[class*=position]",
                    "div[class*=job]",
                    "div[class*=list]",
                    "div[class*=item]",
                    ".search-result",
                    ".result-list",
                    ".intern-list",
                    ".page-content",
                    "div.ice-cream",
                    "div[class*=cream]",
                    "div[class*=card]",
                    "a[class*=intern]",
                    "a[class*=job]",
                    "a[class*=position]",
                    "div[class*=detail]",
                    "div[class*=info]",
                    "div[class*=wrap]",
                    "div[class*=content]",
                    "div[class*=con]",
                    "div[class*=box]",
                    "ul li",
                    "div div div div",
                    "section",
                    "article",
                    "main",
            };

            for (String selector : selectors) {
                try {
                    Elements elements = doc.select(selector);
                    if (!elements.isEmpty()) {
                        out.println("\nSelector '" + selector + "' matched " + elements.size() + " elements");
                        Element first = elements.first();
                        out.println("  First element tag: " + first.tagName());
                        out.println("  First element class: " + first.className());
                        out.println("  First element id: " + first.id());
                        String outerHtml = first.outerHtml();
                        out.println("  First element HTML (first 800 chars): " + outerHtml.substring(0, Math.min(800, outerHtml.length())));
                    }
                } catch (Exception e) {
                    out.println("Selector '" + selector + "' error: " + e.getMessage());
                }
            }

            out.println("\n=== Body structure (top 3 levels) ===");
            Element body = doc.body();
            if (body != null) {
                printStructure(body, 0, 4, out);
            }

            out.println("\n=== Looking for specific text patterns ===");
            String htmlLower = html.toLowerCase();

            String[] searchTerms = {
                    "天/周", "个月", "/天", "薪", "实习", "公司",
                    "intern-item", "position", "job-item", "list-item",
                    "salary", "city", "week", "month",
                    "data-id", "data-jobid", "data-url",
                    "href=\"/intern", "href=\"/job"
            };

            for (String term : searchTerms) {
                int idx = htmlLower.indexOf(term.toLowerCase());
                if (idx != -1) {
                    int start = Math.max(0, idx - 150);
                    int end = Math.min(html.length(), idx + term.length() + 300);
                    out.println("\nFound '" + term + "' at index " + idx + ":");
                    out.println(html.substring(start, end));
                } else {
                    out.println("\n'" + term + "' NOT found in HTML");
                }
            }

            out.println("\n=== All class names containing relevant keywords ===");
            Elements allElements = doc.select("[class]");
            java.util.Set<String> relevantClasses = new java.util.TreeSet<>();
            for (Element el : allElements) {
                String className = el.className();
                if (className.contains("intern") || className.contains("job") || className.contains("position")
                        || className.contains("list") || className.contains("item") || className.contains("card")
                        || className.contains("salary") || className.contains("company") || className.contains("info")
                        || className.contains("detail") || className.contains("wrap") || className.contains("content")
                        || className.contains("search") || className.contains("result") || className.contains("page")
                        || className.contains("cream") || className.contains("box") || className.contains("con")) {
                    relevantClasses.add("<" + el.tagName() + " class=\"" + className + "\">");
                }
            }
            for (String cls : relevantClasses) {
                out.println("  " + cls);
            }

            out.println("\n=== All links with /intern/ ===");
            Elements links = doc.select("a[href*=/intern/]");
            out.println("Found " + links.size() + " links");
            for (int i = 0; i < Math.min(5, links.size()); i++) {
                Element link = links.get(i);
                out.println("  href=" + link.attr("href") + " text=" + link.text().substring(0, Math.min(100, link.text().length())));
                out.println("  parent: <" + link.parent().tagName() + " class=\"" + link.parent().className() + "\">");
                out.println("  grandparent: <" + link.parent().parent().tagName() + " class=\"" + link.parent().parent().className() + "\">");
                String parentHtml = link.parent().outerHtml();
                out.println("  parent HTML (first 500): " + parentHtml.substring(0, Math.min(500, parentHtml.length())));
            }

        } catch (Exception e) {
            out.println("FATAL ERROR: " + e.getMessage());
            e.printStackTrace(out);
        }

        out.close();
        System.out.println("Output written to html-analysis.txt");
    }

    private static void printStructure(Element element, int depth, int maxDepth, PrintWriter out) {
        if (depth > maxDepth) return;
        String indent = "  ".repeat(depth);
        String classAttr = element.className().isEmpty() ? "" : " class=\"" + element.className() + "\"";
        String idAttr = element.id().isEmpty() ? "" : " id=\"" + element.id() + "\"";
        String text = element.ownText().trim();
        String textInfo = text.isEmpty() ? "" : " text=\"" + text.substring(0, Math.min(50, text.length())) + "\"";

        out.println(indent + "<" + element.tagName() + classAttr + idAttr + textInfo + ">");

        for (Element child : element.children()) {
            printStructure(child, depth + 1, maxDepth, out);
        }
    }
}
