package com.example.shixiseng.service;

import com.example.shixiseng.common.InternshipConstants;
import com.example.shixiseng.entity.Company;
import com.example.shixiseng.entity.Internship;
import com.example.shixiseng.repository.CompanyRepository;
import com.example.shixiseng.repository.InternshipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.fontbox.ttf.CmapSubtable;
import org.apache.fontbox.ttf.CmapTable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpiderService {

    private final WebClient webClient;
    private final InternshipRepository internshipRepository;
    private final CompanyRepository companyRepository;

    @Value("${spider.delay}")
    private Long delay;

    @Value("${spider.max-pages}")
    private Integer maxPages;

    private final Random random = new Random();

    private static final String BASE_URL = "https://www.shixiseng.com";

    private static final String FONT_LIST = "  0123456789一师X会四计财场DHLPT聘招工d周l端p年hx设程二五天tCG前KO网SWcgkosw广市月个BF告NRVZ作bfjnrvz三互生人政AJEI件M行QUYaeim软qu银y联";

    private static class ListPageItem {
        String detailUrl;
        String companyName;
        String companyIndustry;
        String companyScale;
        List<String> tags;

        ListPageItem(String detailUrl, String companyName, String companyIndustry, String companyScale, List<String> tags) {
            this.detailUrl = detailUrl;
            this.companyName = companyName;
            this.companyIndustry = companyIndustry;
            this.companyScale = companyScale;
            this.tags = tags;
        }
    }

    public Mono<Void> crawlInternships() {
        log.info("开始爬取实习僧数据...");

        return Flux.range(1, maxPages)
                .concatMap(page -> crawlListPage(page)
                        .delayElement(Duration.ofMillis(delay + random.nextInt(1000))))
                .then();
    }

    private Mono<Void> crawlListPage(int page) {
        String url = BASE_URL + "/interns?page=" + page;
        log.info("爬取列表页 {}: {}", page, url);

        return fetchPage(url)
                .flatMap(html -> {
                    Map<Character, Character> fontMap = buildFontMapFromPage(html);
                    List<ListPageItem> items = parseListPageItems(html, fontMap);

                    String apiUrl = BASE_URL + "/app/interns/search/v2?build_time=" + (System.currentTimeMillis() / 1000) + "&page=" + page + "&type=intern&keyword=&area=&months=&days=&degree=&official=&enterprise=&salary=-0&publishTime=&sortType=&city=&internExtend=";

                    return fetchApiJson(apiUrl)
                            .map(apiJson -> {
                                Map<String, String[]> apiData = parseApiIndustryAndScale(apiJson, fontMap);
                                int enriched = 0;
                                for (ListPageItem item : items) {
                                    String uuid = extractUuidFromUrl(item.detailUrl);
                                    if (uuid != null && apiData.containsKey(uuid)) {
                                        String[] data = apiData.get(uuid);
                                        if (data[0] != null) {
                                            item.companyIndustry = data[0];
                                            enriched++;
                                        }
                                        if (data[1] != null) {
                                            item.companyScale = data[1];
                                            enriched++;
                                        }
                                        if (data.length > 2 && data[2] != null) {
                                            item.tags = Arrays.asList(data[2].split(","));
                                            enriched++;
                                        }
                                    }
                                }
                                log.info("列表页 {} 解析到 {} 个职位, API补充了 {} 项行业/规模/标签信息",
                                        page, items.size(), enriched);
                                return items;
                            })
                            .onErrorResume(e -> {
                                log.warn("API补充数据失败, 仅使用HTML解析: {}", e.getMessage());
                                log.info("列表页 {} 解析到 {} 个职位, 其中 {} 个含行业信息, {} 个含规模信息",
                                        page, items.size(),
                                        items.stream().filter(i -> i.companyIndustry != null).count(),
                                        items.stream().filter(i -> i.companyScale != null).count());
                                return Mono.just(items);
                            });
                })
                .flatMapMany(Flux::fromIterable)
                .onErrorResume(e -> {
                    log.error("爬取列表页 {} 失败: {}", page, e.getMessage());
                    return Flux.empty();
                })
                .concatMap(item -> crawlDetailPage(item)
                        .delayElement(Duration.ofMillis(delay + random.nextInt(500))))
                .then();
    }

    private Mono<String> fetchApiJson(String url) {
        return webClient.get()
                .uri(url)
                .header("User-Agent", getRandomUserAgent())
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", BASE_URL + "/")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(30));
    }

    private Map<String, String[]> parseApiIndustryAndScale(String jsonStr, Map<Character, Character> fontMap) {
        Map<String, String[]> result = new HashMap<>();
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(jsonStr);
            com.fasterxml.jackson.databind.JsonNode dataArray = root.path("msg").path("data");

            if (!dataArray.isArray()) return result;

            Map<Character, Character> dynamicFontMap = buildDynamicFontMap(dataArray);

            if (!dynamicFontMap.isEmpty()) {
                log.info("动态字体映射构建成功，共 {} 个字符", dynamicFontMap.size());
            }

            int scaleDebugCount = 0;
            for (com.fasterxml.jackson.databind.JsonNode item : dataArray) {
                String uuid = item.path("uuid").asText("");
                if (uuid.isEmpty()) continue;

                String industry = decodeHtmlEntities(item.path("industry").asText(""));
                String scaleEncoded = item.path("scale").asText("");

                String validIndustry = null;
                String validScale = null;

                if (!industry.isEmpty() && !isInvalidIndustry(industry)) {
                    validIndustry = industry;
                }

                if (!scaleEncoded.isEmpty()) {
                    validScale = decodeScale(scaleEncoded, dynamicFontMap);
                    if (scaleDebugCount < 3) {
                        log.info("规模解码: encoded长度={}, PUA数={}, 解码结果='{}'",
                                scaleEncoded.length(),
                                scaleEncoded.chars().filter(c -> isPuaChar((char) c)).count(),
                                validScale);
                        scaleDebugCount++;
                    }
                }

                List<String> iTags = new ArrayList<>();
                com.fasterxml.jackson.databind.JsonNode iTagsNode = item.path("i_tags");
                if (iTagsNode.isArray()) {
                    for (com.fasterxml.jackson.databind.JsonNode tagNode : iTagsNode) {
                        String tag = tagNode.asText("").trim();
                        if (!tag.isEmpty()) {
                            iTags.add(tag);
                        }
                    }
                }

                String tagsStr = iTags.isEmpty() ? null : String.join(",", iTags);
                result.put(uuid, new String[]{validIndustry, validScale, tagsStr});
            }

            log.info("API解析: {} 条数据含行业/规模/标签, 行业示例: {}, 规模示例: {}",
                    result.size(),
                    result.values().stream().filter(v -> v[0] != null).limit(3).map(v -> v[0]).collect(java.util.stream.Collectors.joining(", ")),
                    result.values().stream().filter(v -> v[1] != null).limit(3).map(v -> v[1]).collect(java.util.stream.Collectors.joining(", ")));
        } catch (Exception e) {
            log.debug("解析API行业/规模失败: {}", e.getMessage());
        }
        return result;
    }

    private Map<Character, Character> buildDynamicFontMap(com.fasterxml.jackson.databind.JsonNode dataArray) {
        Map<Character, Character> map = new HashMap<>();
        for (com.fasterxml.jackson.databind.JsonNode item : dataArray) {
            String maxsal = decodeHtmlEntities(item.path("maxsal").asText(""));
            int maxsalary = item.path("maxsalary").asInt(-1);
            String minsal = decodeHtmlEntities(item.path("minsal").asText(""));
            int minsalary = item.path("minsalary").asInt(-1);

            if (maxsalary > 0 && !maxsal.isEmpty()) {
                mapPuaToDigits(maxsal, String.valueOf(maxsalary), map);
            }
            if (minsalary > 0 && !minsal.isEmpty()) {
                mapPuaToDigits(minsal, String.valueOf(minsalary), map);
            }
        }

        Set<Character> mappedDigits = new HashSet<>(map.values());
        log.info("动态字体映射: {} 个PUA字符, 覆盖数字: {}", map.size(), mappedDigits);
        return map;
    }

    private void mapPuaToDigits(String encoded, String plaintext, Map<Character, Character> map) {
        if (encoded == null || plaintext == null || encoded.length() != plaintext.length()) return;
        for (int i = 0; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            if (isPuaChar(c)) {
                char digit = plaintext.charAt(i);
                if (Character.isDigit(digit)) {
                    Character existing = map.get(c);
                    if (existing == null || existing == digit) {
                        map.put(c, digit);
                    }
                }
            }
        }
    }

    private String decodeApiText(String text, Map<Character, Character> fontMap) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isPuaChar(c) && fontMap != null && !fontMap.isEmpty()) {
                Character decoded = fontMap.get(c);
                sb.append(decoded != null ? decoded : c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String cleanPuaChars(String text) {
        if (text == null || text.isEmpty()) return text;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (!isPuaChar(text.charAt(i))) {
                sb.append(text.charAt(i));
            }
        }
        return sb.toString();
    }

    private String decodeHtmlEntities(String text) {
        if (text == null || text.isEmpty()) return text;
        StringBuilder result = new StringBuilder();
        Matcher m = Pattern.compile("&#x([0-9a-fA-F]+);?").matcher(text);
        while (m.find()) {
            String hex = m.group(1);
            try {
                int codePoint = Integer.parseInt(hex, 16);
                m.appendReplacement(result, String.valueOf((char) codePoint));
            } catch (NumberFormatException e) {
                m.appendReplacement(result, m.group(0));
            }
        }
        m.appendTail(result);
        return result.toString();
    }

    private String decodeScale(String scaleEncoded, Map<Character, Character> fontMap) {
        if (scaleEncoded == null || scaleEncoded.isEmpty()) return null;

        scaleEncoded = decodeHtmlEntities(scaleEncoded);

        StringBuilder hexDump = new StringBuilder();
        for (int i = 0; i < scaleEncoded.length(); i++) {
            hexDump.append(String.format("%04X ", (int) scaleEncoded.charAt(i)));
        }
        log.info("规模原始数据: 长度={}, hex=[{}]", scaleEncoded.length(), hexDump.toString().trim());

        List<Integer> puaGroupEnds = new ArrayList<>();
        int currentGroupStart = -1;
        int puaCount = 0;
        int lastPuaEnd = -1;

        for (int i = 0; i < scaleEncoded.length(); i++) {
            char c = scaleEncoded.charAt(i);
            if (isPuaChar(c)) {
                if (currentGroupStart == -1) currentGroupStart = i;
                puaCount++;
                lastPuaEnd = i;
            } else {
                if (currentGroupStart != -1) {
                    puaGroupEnds.add(lastPuaEnd);
                    currentGroupStart = -1;
                }
            }
        }
        if (currentGroupStart != -1) {
            puaGroupEnds.add(lastPuaEnd);
        }

        log.info("规模PUA分组: puaCount={}, groupCount={}, groups={}", puaCount, puaGroupEnds.size(), puaGroupEnds);

        boolean hasYishang = containsYishang(scaleEncoded);
        boolean hasYixia = containsYixia(scaleEncoded);
        boolean hasShaoyu = containsShaoyu(scaleEncoded);

        String decoded = tryFontDecode(scaleEncoded, fontMap);
        if (decoded != null) {
            String fuzzyResult = fuzzyMatchScale(decoded);
            if (fuzzyResult != null) {
                log.info("规模结果(字体解码+模糊匹配): {}", fuzzyResult);
                return fuzzyResult;
            }
            log.info("规模结果(字体解码): {}", decoded);
            return decoded;
        }

        if (puaGroupEnds.size() >= 2) {
            int firstGroupPuaCount = countPuaInRange(scaleEncoded, 0, puaGroupEnds.get(0) + 1);
            int secondGroupPuaCount = countPuaInRange(scaleEncoded, puaGroupEnds.get(0) + 1, scaleEncoded.length());

            String structResult = matchByTwoGroups(firstGroupPuaCount, secondGroupPuaCount, hasYishang);
            if (structResult != null) {
                log.info("规模结果(双组PUA匹配): group1={}, group2={}, 结果={}", firstGroupPuaCount, secondGroupPuaCount, structResult);
                return structResult;
            }
        }

        if (hasYishang) {
            String result = (puaCount <= 5) ? "2000人以上" : "10000人以上";
            log.info("规模结果(以上模式): puaCount={}, 结果={}", puaCount, result);
            return result;
        }

        if (hasYixia || hasShaoyu) {
            String result = (puaCount <= 3) ? "少于50人" : "20人以下";
            log.info("规模结果(以下/少于模式): puaCount={}, 结果={}", puaCount, result);
            return result;
        }

        log.warn("规模解析失败: encoded长度={}, puaCount={}, groupCount={}", scaleEncoded.length(), puaCount, puaGroupEnds.size());
        return null;
    }

    private int countPuaInRange(String s, int start, int end) {
        int count = 0;
        for (int i = start; i < end && i < s.length(); i++) {
            if (isPuaChar(s.charAt(i))) count++;
        }
        return count;
    }

    private boolean containsYishang(String s) {
        for (int i = 0; i < s.length() - 1; i++) {
            if (s.charAt(i) == '\u4ee5' && s.charAt(i + 1) == '\u4e0a') return true;
        }
        return false;
    }

    private boolean containsYixia(String s) {
        for (int i = 0; i < s.length() - 1; i++) {
            if (s.charAt(i) == '\u4ee5' && s.charAt(i + 1) == '\u4e0b') return true;
        }
        return false;
    }

    private boolean containsShaoyu(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\u5c11') return true;
        }
        return false;
    }

    private String matchByTwoGroups(int group1Pua, int group2Pua, boolean hasYishang) {
        if (group1Pua == 2 && group2Pua == 3) return "20-99人";
        if (group1Pua == 2 && group2Pua == 4) return "50-150人";
        if (group1Pua == 3 && group2Pua == 3) return "100-499人";
        if (group1Pua == 3 && group2Pua == 4) return "150-500人";
        if (group1Pua == 3 && group2Pua == 5) return "500-2000人";
        if (group1Pua == 4 && group2Pua == 4) return "1000-9999人";
        if (group1Pua == 4 && group2Pua == 5) return "1000-9999人";
        if (group1Pua == 1 && group2Pua == 3) return "20-99人";
        if (group1Pua == 1 && group2Pua == 4) return "50-150人";
        if (group1Pua == 4 && group2Pua == 6) return "10000人以上";
        return null;
    }

    private boolean isPuaChar(char c) {
        return (c >= 0xE000 && c <= 0xF8FF)
                || (c >= 0xF0000 && c <= 0xFFFFD)
                || (c >= 0x100000 && c <= 0x10FFFD);
    }

    private String tryFontDecode(String scaleEncoded, Map<Character, Character> fontMap) {
        if (fontMap == null || fontMap.isEmpty()) return null;

        StringBuilder sb = new StringBuilder();
        int puaTotal = 0;
        int puaDecoded = 0;
        boolean lastWasPua = false;

        for (int i = 0; i < scaleEncoded.length(); i++) {
            char c = scaleEncoded.charAt(i);
            if (isPuaChar(c)) {
                puaTotal++;
                Character mapped = fontMap.get(c);
                if (mapped != null) {
                    sb.append(mapped);
                    puaDecoded++;
                }
                lastWasPua = true;
            } else if (c == '\u4ee5' && i + 1 < scaleEncoded.length() && scaleEncoded.charAt(i + 1) == '\u4e0a') {
                sb.append("以上");
                i++;
                lastWasPua = false;
            } else if (c == '\u4ee5' && i + 1 < scaleEncoded.length() && scaleEncoded.charAt(i + 1) == '\u4e0b') {
                sb.append("以下");
                i++;
                lastWasPua = false;
            } else if (c == '\u5c11') {
                sb.append("少于");
                lastWasPua = false;
            } else if (c >= 0x4e00 && c <= 0x9fff) {
                sb.append(c);
                lastWasPua = false;
            } else if (lastWasPua) {
                sb.append('-');
                lastWasPua = false;
            }
        }

        if (puaTotal == 0 || puaDecoded < puaTotal) return null;

        String result = sb.toString();
        if (result.contains("-") && result.matches("\\d+-\\d+")) {
            return result + "人";
        }
        if (result.contains("以上") && result.matches("\\d+以上")) {
            return result.replace("以上", "") + "人以上";
        }
        if (result.contains("以下") && result.matches("\\d+以下")) {
            return result.replace("以下", "") + "人以下";
        }
        if (result.contains("少于") && result.matches("少于\\d+")) {
            return result + "人";
        }

        return null;
    }

    private String fuzzyMatchScale(String decoded) {
        if (decoded == null || decoded.isEmpty()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(decoded);
        List<String> numbers = new ArrayList<>();
        while (m.find()) numbers.add(m.group(1));

        if (numbers.isEmpty()) return null;

        for (String known : KNOWN_SCALES) {
            java.util.regex.Matcher km = java.util.regex.Pattern.compile("(\\d+)").matcher(known);
            List<String> knownNums = new ArrayList<>();
            while (km.find()) knownNums.add(km.group(1));

            if (numbers.size() == knownNums.size()) {
                boolean allMatch = true;
                for (int i = 0; i < numbers.size(); i++) {
                    if (!numbers.get(i).equals(knownNums.get(i))) {
                        allMatch = false;
                        break;
                    }
                }
                if (allMatch) return known;
            }
        }

        if (decoded.contains("-") && numbers.size() >= 2) {
            try {
                int low = Integer.parseInt(numbers.get(0));
                int high = Integer.parseInt(numbers.get(1));
                if (low > 0 && high > low && high <= 100000) {
                    return low + "-" + high + "人";
                }
            } catch (NumberFormatException ignored) {}
        }

        if (decoded.contains("以上") && numbers.size() >= 1) {
            try {
                int num = Integer.parseInt(numbers.get(0));
                if (num > 0) return num + "人以上";
            } catch (NumberFormatException ignored) {}
        }

        return null;
    }

    private static final String[] KNOWN_SCALES = {
            "少于50人", "50-150人", "150-500人", "500-2000人", "2000人以上",
            "100-499人", "1000-9999人", "100-299人", "300-999人",
            "20-99人", "20人以下", "10000人以上"
    };

    private String extractOrBuildScale(String text) {
        if (text == null || text.isEmpty()) return null;

        Matcher m = Pattern.compile("(\\d+-\\d+人|\\d+人以上|\\d+人以下|少于\\d+人|\\d+人)").matcher(text);
        if (m.find()) return m.group(1);

        m = Pattern.compile("(\\d+-\\d+)").matcher(text);
        if (m.find()) {
            String range = m.group(1);
            String matched = matchKnownScale(range);
            if (matched != null) return matched;
            return range + "人";
        }

        m = Pattern.compile("(\\d+)以上").matcher(text);
        if (m.find()) {
            String matched = matchKnownScale(m.group(1) + "以上");
            if (matched != null) return matched;
            return m.group(1) + "人以上";
        }

        m = Pattern.compile("少于(\\d+)").matcher(text);
        if (m.find()) return "少于" + m.group(1) + "人";

        m = Pattern.compile("(\\d{2,})").matcher(text);
        if (m.find()) {
            int num = Integer.parseInt(m.group(1));
            if (num >= 10 && num <= 100000) {
                String matched = matchKnownScale(String.valueOf(num));
                if (matched != null) return matched;
                return num + "人";
            }
        }

        return matchKnownScale(text);
    }

    private String matchKnownScale(String partial) {
        if (partial == null || partial.isEmpty()) return null;
        for (String scale : KNOWN_SCALES) {
            if (scale.contains(partial) || partial.contains(scale.replaceAll("[人以上以下少于]", ""))) {
                return scale;
            }
        }
        return null;
    }

    private String extractUuidFromUrl(String url) {
        if (url == null) return null;
        Pattern p = Pattern.compile("/intern/(inn_[a-zA-Z0-9]+)");
        Matcher m = p.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    private Mono<String> fetchPage(String url) {
        return webClient.get()
                .uri(url)
                .header("User-Agent", getRandomUserAgent())
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", BASE_URL + "/")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(30));
    }

    private List<String> parseDetailUrls(String html) {
        List<String> urls = new ArrayList<>();
        Document doc = Jsoup.parse(html);

        Elements links = doc.select(".intern-wrap.intern-item .f-l.intern-detail__job a");
        if (links.isEmpty()) {
            links = doc.select("a[href*='/intern/inn']");
        }
        if (links.isEmpty()) {
            links = doc.select("a[href*='/intern/']");
        }
        if (links.isEmpty()) {
            links = doc.select(".intern-item a[href*='/intern/']");
        }

        for (Element link : links) {
            String href = link.attr("href");
            if (href != null && !href.isEmpty() && href.contains("/intern/")) {
                if (!href.startsWith("http")) {
                    href = BASE_URL + (href.startsWith("/") ? href : "/" + href);
                }
                if (!urls.contains(href)) {
                    urls.add(href);
                }
            }
        }

        if (urls.isEmpty()) {
            logAllLinks(doc);
        }

        return urls;
    }

    private List<ListPageItem> parseListPageItems(String html, Map<Character, Character> fontMap) {
        List<ListPageItem> items = new ArrayList<>();
        Document doc = Jsoup.parse(html);

        Elements cards = doc.select(".intern-wrap.intern-item");
        if (cards.isEmpty()) {
            cards = doc.select("[class*='intern-item'], [class*='intern-wrap']");
        }

        for (Element card : cards) {
            String detailUrl = null;
            Element linkElem = card.selectFirst(".f-l.intern-detail__job a");
            if (linkElem == null) {
                linkElem = card.selectFirst("a[href*='/intern/inn']");
            }
            if (linkElem == null) {
                linkElem = card.selectFirst("a[href*='/intern/']");
            }
            if (linkElem != null) {
                String href = linkElem.attr("href");
                if (href != null && !href.isEmpty() && href.contains("/intern/")) {
                    if (!href.startsWith("http")) {
                        href = BASE_URL + (href.startsWith("/") ? href : "/" + href);
                    }
                    detailUrl = href;
                }
            }

            if (detailUrl == null) continue;

            String companyName = null;
            String companyIndustry = null;
            String companyScale = null;

            Element companySection = card.selectFirst(".f-r.intern-detail__company");
            if (companySection == null) {
                companySection = card.selectFirst(".intern-detail__company");
            }
            if (companySection == null) {
                companySection = card.selectFirst("[class*='company']");
            }

            if (companySection != null) {
                Element nameElem = companySection.selectFirst(".name, a, .com-name");
                if (nameElem != null) {
                    companyName = decodeFull(nameElem.text().trim(), fontMap);
                }

                Element comClassElem = companySection.selectFirst(".com-class");
                if (comClassElem != null) {
                    String rawText = comClassElem.text().trim();
                    String decoded = decodeFull(rawText, fontMap);
                    if (!decoded.isEmpty() && !isInvalidIndustry(decoded)) {
                        companyIndustry = decoded;
                    }
                }

                Element comNumElem = companySection.selectFirst(".com-num");
                if (comNumElem != null) {
                    String rawText = comNumElem.text().trim();
                    String decoded = decodeFull(rawText, fontMap);
                    String scale = extractScale(decoded);
                    if (scale != null) {
                        companyScale = scale;
                    } else if (!decoded.isEmpty() && decoded.contains("人")) {
                        companyScale = decoded;
                    }
                }

                if (companyIndustry == null || companyScale == null) {
                    Elements tagElems = companySection.select(".tag, [class*='tag'], span, div");
                    for (Element tag : tagElems) {
                        String text = decodeFull(tag.text().trim(), fontMap);
                        if (text.isEmpty() || text.length() > 30) continue;
                        if (companyName != null && text.equals(companyName)) continue;
                        if (isInvalidIndustry(text)) continue;

                        if (companyIndustry == null) {
                            String industry = extractIndustry(text);
                            if (industry != null) {
                                companyIndustry = industry;
                                continue;
                            }
                        }
                        if (companyScale == null) {
                            String scale = extractScale(text);
                            if (scale != null) {
                                companyScale = scale;
                                continue;
                            }
                        }
                    }
                }
            }

            if (companyIndustry == null || companyScale == null) {
                Elements allTextElems = card.select("span, div, p, a, li");
                for (Element elem : allTextElems) {
                    String text = decodeFull(elem.text().trim(), fontMap);
                    if (text.isEmpty() || text.length() > 30) continue;
                    if (companyName != null && text.equals(companyName)) continue;
                    if (isInvalidIndustry(text)) continue;

                    if (companyIndustry == null) {
                        String industry = extractIndustry(text);
                        if (industry != null) {
                            companyIndustry = industry;
                            continue;
                        }
                    }
                    if (companyScale == null) {
                        String scale = extractScale(text);
                        if (scale != null) {
                            companyScale = scale;
                            continue;
                        }
                    }
                    if (companyIndustry != null && companyScale != null) break;
                }
            }

            if (companyIndustry == null || companyScale == null) {
                String cardText = decodeFull(card.text().trim(), fontMap);
                String[] parts = cardText.split("\\s+");
                for (String part : parts) {
                    part = part.trim();
                    if (part.isEmpty() || part.length() > 30) continue;
                    if (companyName != null && part.equals(companyName)) continue;
                    if (isInvalidIndustry(part)) continue;

                    if (companyIndustry == null) {
                        String industry = extractIndustry(part);
                        if (industry != null) {
                            companyIndustry = industry;
                            continue;
                        }
                    }
                    if (companyScale == null) {
                        String scale = extractScale(part);
                        if (scale != null) {
                            companyScale = scale;
                        }
                    }
                }
            }

            items.add(new ListPageItem(detailUrl, companyName, companyIndustry, companyScale, null));
        }

        if (items.isEmpty()) {
            List<String> urls = parseDetailUrls(html);
            for (String url : urls) {
                items.add(new ListPageItem(url, null, null, null, null));
            }
        }

        return items;
    }

    private void logAllLinks(Document doc) {
        Elements allLinks = doc.select("a[href]");
        log.warn("未找到详情URL，页面共有 {} 个链接", allLinks.size());
        int count = 0;
        for (Element link : allLinks) {
            String href = link.attr("href");
            if (href.contains("intern") || href.contains("job") || href.contains("inn_")) {
                log.warn("  相关链接: href={} text={}", href, link.text().substring(0, Math.min(50, link.text().length())));
                count++;
                if (count >= 10) break;
            }
        }
        if (count == 0) {
            for (int i = 0; i < Math.min(10, allLinks.size()); i++) {
                Element link = allLinks.get(i);
                log.warn("  示例链接[{}]: href={} text={}", i, link.attr("href"),
                        link.text().substring(0, Math.min(50, link.text().length())));
            }
        }

        Elements divs = doc.select("div[class]");
        log.warn("页面共有 {} 个div元素", divs.size());
        java.util.Set<String> classSet = new java.util.LinkedHashSet<>();
        for (Element div : divs) {
            String cls = div.className();
            if (cls.contains("intern") || cls.contains("job") || cls.contains("position")
                    || cls.contains("list") || cls.contains("item") || cls.contains("card")
                    || cls.contains("detail") || cls.contains("cream") || cls.contains("wrap")) {
                classSet.add("<" + div.tagName() + " class=\"" + cls + "\">");
            }
        }
        for (String cls : classSet) {
            log.warn("  相关class: {}", cls);
        }
    }

    private Mono<Void> crawlDetailPage(ListPageItem listItem) {
        String url = listItem.detailUrl;
        log.info("爬取详情页: {}", url);

        return fetchPage(url)
                .flatMap(html -> {
                    Map<Character, Character> fontMap = buildFontMapFromPage(html);
                    Internship internship = parseDetailPage(html, fontMap, url);

                    if (internship != null && internship.getTitle() != null && !internship.getTitle().isEmpty()) {
                        if (listItem.companyIndustry != null) {
                            internship.setCompanyIndustry(listItem.companyIndustry);
                        }
                        if (listItem.companyScale != null) {
                            internship.setCompanyScale(listItem.companyScale);
                        }
                        if (internship.getCompanyName() == null && listItem.companyName != null) {
                            internship.setCompanyName(listItem.companyName);
                        }
                        if (listItem.tags != null && !listItem.tags.isEmpty() && (internship.getTags() == null || internship.getTags().isEmpty())) {
                            internship.setTags(listItem.tags);
                        }
                        return saveInternship(internship);
                    } else {
                        log.warn("详情页解析失败，无有效数据: {}", url);
                        return Mono.empty();
                    }
                })
                .onErrorResume(e -> {
                    log.error("爬取详情页失败 {}: {}", url, e.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    private Map<Character, Character> buildFontMapFromPage(String html) {
        Map<Character, Character> fontMap = new HashMap<>();

        String base64Str = extractBase64Font(html);
        if (base64Str == null) {
            log.warn("未找到base64字体数据");
            return fontMap;
        }

        try {
            byte[] fontData = java.util.Base64.getDecoder().decode(base64Str);
            fontMap = parseFontByGlyphOrder(fontData);
        } catch (Exception e) {
            log.error("解析字体失败: {}", e.getMessage());
        }

        if (!fontMap.isEmpty()) {
            log.info("字体映射解析成功，共 {} 个字符", fontMap.size());
        } else {
            log.error("字体映射解析失败");
        }

        return fontMap;
    }

    private String extractBase64Font(String html) {
        // 策略1: 严格匹配 @font-face 中完整的字体定义
        Pattern pattern1 = Pattern.compile("@font-face\\s*\\{[^}]*font-family[^}]*myFont[^}]*src:\\s*url\\(data:[^;]+;base64,([A-Za-z0-9+/=]{1000,})\\)", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher matcher1 = pattern1.matcher(html);
        if (matcher1.find()) {
            String base64 = matcher1.group(1);
            log.debug("✓ 策略1找到base64字体数据，长度: {}", base64.length());
            return base64;
        }
        
        // 策略2: 匹配所有 @font-face 中的 base64 数据（较长的）
        Pattern pattern2 = Pattern.compile("@font-face\\s*\\{[^}]*base64,([A-Za-z0-9+/=]{1000,})", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher matcher2 = pattern2.matcher(html);
        if (matcher2.find()) {
            String base64 = matcher2.group(1);
            log.debug("✓ 策略2找到base64字体数据，长度: {}", base64.length());
            return base64;
        }
        
        // 策略3: 尝试查找超过1000字节的片段
        Pattern pattern4 = Pattern.compile("base64,([A-Za-z0-9+/=]{1000,})");
        Matcher matcher4 = pattern4.matcher(html);
        if (matcher4.find()) {
            String base64 = matcher4.group(1);
            log.debug("✓ 策略3找到足够长的base64，长度: {}", base64.length());
            return base64;
        }
        
        log.warn("未找到合适的base64字体数据！");
        return null;
    }

    private Map<Character, Character> parseFontByGlyphOrder(byte[] fontData) {
        Map<Character, Character> fontMap = new HashMap<>();

        try (ByteArrayInputStream is = new ByteArrayInputStream(fontData)) {
            TTFParser parser = new TTFParser();
            TrueTypeFont ttf = parser.parse(is);

            CmapTable cmapTable = ttf.getCmap();
            if (cmapTable == null) {
                log.warn("字体文件无cmap表");
                ttf.close();
                return fontMap;
            }

            CmapSubtable bestCmap = findBestCmap(cmapTable);
            if (bestCmap == null) {
                log.warn("未找到合适的cmap子表");
                ttf.close();
                return fontMap;
            }

            Map<Integer, Integer> codeToGlyphId = new HashMap<>();
            for (int code = 0xE000; code <= 0xF8FF; code++) {
                try {
                    int glyphId = bestCmap.getGlyphId(code);
                    if (glyphId > 0) {
                        codeToGlyphId.put(code, glyphId);
                    }
                } catch (Exception e) {
                    // skip
                }
            }
            log.debug("私用区映射数量: {}", codeToGlyphId.size());

            for (Map.Entry<Integer, Integer> entry : codeToGlyphId.entrySet()) {
                int code = entry.getKey();
                int glyphId = entry.getValue();

                if (glyphId >= 2 && (glyphId - 2) < FONT_LIST.length()) {
                    char realChar = FONT_LIST.charAt(glyphId - 2);
                    fontMap.put((char) code, realChar);
                }
            }

            ttf.close();
        } catch (IOException e) {
            log.warn("TTFParser解析失败: {}，尝试原始二进制解析", e.getMessage());
            fontMap = parseFontByRawBinary(fontData);
        }

        return fontMap;
    }

    private CmapSubtable findBestCmap(CmapTable cmapTable) {
        CmapSubtable bestCmap = null;
        for (CmapSubtable subtable : cmapTable.getCmaps()) {
            if (subtable.getPlatformId() == 3 && subtable.getPlatformEncodingId() == 1) {
                bestCmap = subtable;
                break;
            }
        }
        if (bestCmap == null) {
            for (CmapSubtable subtable : cmapTable.getCmaps()) {
                if (subtable.getPlatformId() == 0) {
                    bestCmap = subtable;
                    break;
                }
            }
        }
        if (bestCmap == null && cmapTable.getCmaps().length > 0) {
            bestCmap = cmapTable.getCmaps()[0];
        }
        return bestCmap;
    }

    private Map<Character, Character> parseFontByRawBinary(byte[] data) {
        Map<Character, Character> fontMap = new HashMap<>();

        try {
            int numTables = readU16(data, 4);
            if (numTables <= 0 || numTables > 100) {
                log.warn("无效的table数量: {}", numTables);
                return fontMap;
            }

            int cmapOffset = findTableOffset(data, numTables, "cmap");
            if (cmapOffset < 0) {
                log.warn("未找到cmap表");
                return fontMap;
            }

            int numSubtables = readU16(data, cmapOffset + 2);

            int bestSubtableOffset = -1;
            for (int i = 0; i < numSubtables; i++) {
                int recOffset = cmapOffset + 4 + i * 8;
                int platformId = readU16(data, recOffset);
                int encodingId = readU16(data, recOffset + 2);
                int subtableOffset = cmapOffset + readU32(data, recOffset + 4);

                if (platformId == 3 && encodingId == 1) {
                    bestSubtableOffset = subtableOffset;
                } else if (platformId == 0 && bestSubtableOffset < 0) {
                    bestSubtableOffset = subtableOffset;
                }
            }

            if (bestSubtableOffset < 0 && numSubtables > 0) {
                int recOffset = cmapOffset + 4;
                bestSubtableOffset = cmapOffset + readU32(data, recOffset + 4);
            }

            if (bestSubtableOffset < 0) return fontMap;

            int format = readU16(data, bestSubtableOffset);
            log.info("原始二进制解析: cmap格式={}", format);

            Map<Integer, Integer> codeToGlyphId = new HashMap<>();

            if (format == 4) {
                codeToGlyphId = parseCmapFormat4Raw(data, bestSubtableOffset);
            } else if (format == 12) {
                codeToGlyphId = parseCmapFormat12Raw(data, bestSubtableOffset);
            } else {
                log.warn("不支持的cmap格式: {}", format);
                return fontMap;
            }

            log.info("原始二进制解析到 {} 个私用区映射", codeToGlyphId.size());

            for (Map.Entry<Integer, Integer> entry : codeToGlyphId.entrySet()) {
                int code = entry.getKey();
                int glyphId = entry.getValue();

                if (glyphId >= 2 && (glyphId - 2) < FONT_LIST.length()) {
                    char realChar = FONT_LIST.charAt(glyphId - 2);
                    fontMap.put((char) code, realChar);
                }
            }

        } catch (Exception e) {
            log.error("原始二进制解析失败: {}", e.getMessage(), e);
        }

        return fontMap;
    }

    private Map<Integer, Integer> parseCmapFormat4Raw(byte[] data, int offset) {
        Map<Integer, Integer> codeToGlyph = new HashMap<>();

        int segCountX2 = readU16(data, offset + 6);
        int segCount = segCountX2 / 2;

        int endCodesOffset = offset + 14;
        int startCodesOffset = endCodesOffset + segCountX2 + 2;
        int idDeltaOffset = startCodesOffset + segCountX2;
        int idRangeOffsetOffset = idDeltaOffset + segCountX2;

        for (int i = 0; i < segCount; i++) {
            int endCode = readU16(data, endCodesOffset + i * 2);
            int startCode = readU16(data, startCodesOffset + i * 2);
            int idDelta = (short) readU16(data, idDeltaOffset + i * 2);
            int idRangeOffset = readU16(data, idRangeOffsetOffset + i * 2);

            if (endCode == 0xFFFF) break;

            for (int code = startCode; code <= endCode; code++) {
                int glyphId;
                if (idRangeOffset == 0) {
                    glyphId = (code + idDelta) & 0xFFFF;
                } else {
                    int glyphIndexOffset = idRangeOffsetOffset + i * 2 + idRangeOffset + (code - startCode) * 2;
                    if (glyphIndexOffset + 2 <= data.length) {
                        glyphId = readU16(data, glyphIndexOffset);
                        if (glyphId != 0) {
                            glyphId = (glyphId + idDelta) & 0xFFFF;
                        }
                    } else {
                        continue;
                    }
                }

                if (glyphId > 0 && code >= 0xE000 && code <= 0xF8FF) {
                    codeToGlyph.put(code, glyphId);
                }
            }
        }

        return codeToGlyph;
    }

    private Map<Integer, Integer> parseCmapFormat12Raw(byte[] data, int offset) {
        Map<Integer, Integer> codeToGlyph = new HashMap<>();

        int numGroups = readU32(data, offset + 12);
        for (int i = 0; i < numGroups; i++) {
            int groupOffset = offset + 16 + i * 12;
            long startCode = readU32(data, groupOffset) & 0xFFFFFFFFL;
            long endCode = readU32(data, groupOffset + 4) & 0xFFFFFFFFL;
            long startGlyphId = readU32(data, groupOffset + 8) & 0xFFFFFFFFL;

            for (long code = startCode; code <= endCode; code++) {
                int glyphId = (int) ((startGlyphId + (code - startCode)) & 0xFFFFFFFFL);
                if (glyphId > 0 && code >= 0xE000 && code <= 0xF8FF) {
                    codeToGlyph.put((int) code, glyphId);
                }
            }
        }

        return codeToGlyph;
    }

    private int findTableOffset(byte[] data, int numTables, String tag) {
        for (int i = 0; i < numTables; i++) {
            int offset = 12 + i * 16;
            if (offset + 4 > data.length) break;
            String tableTag = new String(data, offset, 4);
            if (tag.equals(tableTag)) {
                return readU32(data, offset + 8);
            }
        }
        return -1;
    }

    private static int readU16(byte[] data, int offset) {
        if (offset + 2 > data.length) return 0;
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    private static int readU32(byte[] data, int offset) {
        if (offset + 4 > data.length) return 0;
        return ((data[offset] & 0xFF) << 24) | ((data[offset + 1] & 0xFF) << 16) |
               ((data[offset + 2] & 0xFF) << 8) | (data[offset + 3] & 0xFF);
    }

    private String decodeFontText(String text, Map<Character, Character> fontMap) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isPuaChar(c)) {
                Character decoded = fontMap.get(c);
                sb.append(decoded != null ? decoded : c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String decodeHtmlEntities(String text, Map<Character, Character> fontMap) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder sb = new StringBuilder();
        Pattern entityPattern = Pattern.compile("&#x([0-9a-fA-F]{4,6});?");
        Matcher matcher = entityPattern.matcher(text);

        int lastEnd = 0;
        while (matcher.find()) {
            sb.append(text, lastEnd, matcher.start());
            try {
                int codePoint = Integer.parseInt(matcher.group(1), 16);
                if (codePoint >= 0xE000 && codePoint <= 0xF8FF) {
                    Character decoded = fontMap.get((char) codePoint);
                    sb.append(decoded != null ? decoded : (char) codePoint);
                } else {
                    sb.append((char) codePoint);
                }
            } catch (NumberFormatException e) {
                sb.append(matcher.group());
            }
            lastEnd = matcher.end();
        }
        sb.append(text.substring(lastEnd));

        return sb.toString();
    }

    private String decodeFull(String text, Map<Character, Character> fontMap) {
        String result = decodeHtmlEntities(text, fontMap);
        result = decodeFontText(result, fontMap);
        return result;
    }

    private Internship parseDetailPage(String html, Map<Character, Character> fontMap, String url) {
        log.debug("=== 开始解析详情页 ===");
        log.debug("URL: {}", url);
        log.debug("完整HTML (前8000字符): {}", html.substring(0, Math.min(html.length(), 8000)));
        
        Document doc = Jsoup.parse(html);
        Internship internship = new Internship();

        String jobId = extractJobIdFromUrl(url);
        internship.setJobId(jobId);

        Element titleElem = doc.selectFirst(".new_job_name span, .job_name span, .job-title, h1");
        if (titleElem != null) {
            internship.setTitle(decodeFull(titleElem.text().trim(), fontMap));
        }

        if (internship.getTitle() == null || internship.getTitle().isEmpty()) {
            String pageTitle = doc.title();
            if (pageTitle != null && pageTitle.contains("招聘")) {
                internship.setTitle(pageTitle.split("招聘")[0].trim());
            }
        }

        Element companyElem = doc.selectFirst(".com_intro .com-name, .com-name, .company-name");
        if (companyElem != null) {
            internship.setCompanyName(decodeFull(companyElem.text().trim(), fontMap));
        }

        Element salaryElem = doc.selectFirst(".job_money.cutom_font, .job_money");
        if (salaryElem == null) {
            salaryElem = findSalaryElement(doc, fontMap);
        }
        if (salaryElem != null) {
            String salaryText = decodeFull(salaryElem.text().trim(), fontMap);
            log.info("薪资元素匹配: class={}, text={}", salaryElem.className(), salaryText);
            if (!salaryText.contains("天/周") && !salaryText.contains("个月")) {
                parseSalary(salaryText, internship);
            } else {
                log.warn("薪资选择器匹配到了时间信息，跳过: {}", salaryText);
            }
        }

        Element cityElem = doc.selectFirst(".job_position, .job-area, [class*='position'], [class*='city']");
        if (cityElem != null) {
            String city = decodeFull(cityElem.text().trim(), fontMap);
            internship.setCity(city);
        }

        Element weekElem = doc.selectFirst(".job_week, [class*='week']");
        if (weekElem != null) {
            String weekText = decodeFull(weekElem.text().trim(), fontMap);
            parseWorkDays(weekText, internship);
        }

        Element monthElem = doc.selectFirst(".job_month, [class*='month']");
        if (monthElem != null) {
            String monthText = decodeFull(monthElem.text().trim(), fontMap);
            parseInternshipMonths(monthText, internship);
        }

        Elements detailItems = doc.select(".job_detail .item, .job-info span, .job_detail span");
        for (Element item : detailItems) {
            String text = decodeFull(item.text().trim(), fontMap);
            if (text.contains("天/周") && internship.getWorkDaysPerWeek() == null) {
                parseWorkDays(text, internship);
            } else if (text.contains("个月") && internship.getInternshipMonths() == null) {
                parseInternshipMonths(text, internship);
            } else if (text.contains("市") || text.contains("省") || text.contains("北京") ||
                       text.contains("上海") || text.contains("广州") || text.contains("深圳")) {
                if (internship.getCity() == null || internship.getCity().isEmpty()) {
                    internship.setCity(text);
                }
            }
        }

        if (internship.getWorkDaysPerWeek() == null || internship.getInternshipMonths() == null) {
            Elements allSpans = doc.select("span, p, div");
            for (Element span : allSpans) {
                String text = decodeFull(span.text().trim(), fontMap);
                if (text.contains("天/周") && internship.getWorkDaysPerWeek() == null) {
                    parseWorkDays(text, internship);
                } else if (text.contains("个月") && internship.getInternshipMonths() == null) {
                    parseInternshipMonths(text, internship);
                }
                if (internship.getWorkDaysPerWeek() != null && internship.getInternshipMonths() != null) {
                    break;
                }
            }
        }

        Element degreeElem = doc.selectFirst(".job_academic, [class*='academic'], [class*='degree']");
        if (degreeElem != null) {
            internship.setDegreeRequired(decodeFull(degreeElem.text().trim(), fontMap));
        }

        Elements goodElems = doc.select(".job_good_list li, .job_good_list span, .job-good span");
        List<String> benefits = new ArrayList<>();
        for (Element good : goodElems) {
            String text = decodeFull(good.text().trim(), fontMap);
            if (!text.isEmpty()) {
                benefits.add(text);
            }
        }
        if (!benefits.isEmpty()) {
            internship.setBenefits(benefits);
        }

        parseCompanyInfo(doc, fontMap, internship);

        Elements tagElems = doc.select(".job-label span, .job_tag span, [class*='label'] span, [class*='tag'] span");
        List<String> tags = new ArrayList<>();
        for (Element tagElem : tagElems) {
            String tag = decodeFull(tagElem.text().trim(), fontMap);
            if (!tag.isEmpty() && tag.length() < 20) {
                tags.add(tag);
            }
        }
        if (!tags.isEmpty()) {
            internship.setTags(tags);
        }

        Element descElem = doc.selectFirst(".job_part, .job-desc, .job_description, [class*='description']");
        if (descElem != null) {
            internship.setDescription(decodeFull(descElem.text().trim(), fontMap));
        }

        setCategoryFromTitle(internship);
        internship.setCrawlTime(LocalDateTime.now());
        internship.setUpdateTime(LocalDateTime.now());
        internship.setStatus("active");

        log.info("解析详情页: title={}, company={}, salary={}, days={}, months={}, city={}",
                internship.getTitle(), internship.getCompanyName(), internship.getSalary(),
                internship.getWorkDaysPerWeek(), internship.getInternshipMonths(), internship.getCity());

        return internship;
    }

    private Element findSalaryElement(Document doc, Map<Character, Character> fontMap) {
        Elements cutomFonts = doc.select(".cutom_font");
        for (Element elem : cutomFonts) {
            String className = elem.className().toLowerCase();
            if (className.contains("money") || className.contains("salary") || className.contains("pay")) {
                return elem;
            }
        }

        for (Element elem : cutomFonts) {
            String parentClass = elem.parent() != null ? elem.parent().className().toLowerCase() : "";
            String grandParentClass = elem.parent() != null && elem.parent().parent() != null
                    ? elem.parent().parent().className().toLowerCase() : "";
            if (parentClass.contains("money") || parentClass.contains("salary") || parentClass.contains("pay")
                    || grandParentClass.contains("money") || grandParentClass.contains("salary")) {
                return elem;
            }
        }

        for (Element elem : cutomFonts) {
            String text = decodeFull(elem.text().trim(), fontMap);
            if (text.contains("/天") || text.contains("元/")) {
                boolean hasTimeKeyword = text.contains("天/周") || text.contains("个月");
                if (!hasTimeKeyword) {
                    return elem;
                }
            }
        }

        return null;
    }

    private String extractJobIdFromUrl(String url) {
        if (url == null) return java.util.UUID.randomUUID().toString();
        String[] parts = url.split("/");
        String last = parts[parts.length - 1];
        if (last.contains("?")) {
            last = last.substring(0, last.indexOf("?"));
        }
        return last.isEmpty() ? java.util.UUID.randomUUID().toString() : last;
    }

    private void parseCompanyInfo(Document doc, Map<Character, Character> fontMap, Internship internship) {
        log.debug("=== 开始解析公司信息 ===");

        // 策略1: 精确CSS选择器 - 最可靠的方式
        // .com-class = 行业, .com-num = 规模, .com-financing = 融资阶段
        // 这些元素的内容可能使用了字体加密(cutom_font)，需要解码
        if (internship.getCompanyIndustry() == null) {
            Element comClass = doc.selectFirst(".com-class");
            if (comClass != null) {
                String rawText = comClass.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                log.info("从.com-class提取到行业: raw={}, decoded={}", rawText, decoded);
                if (!decoded.isEmpty() && !isInvalidIndustry(decoded)) {
                    internship.setCompanyIndustry(decoded);
                }
            }
        }

        if (internship.getCompanyScale() == null) {
            Element comNum = doc.selectFirst(".com-num");
            if (comNum != null) {
                String rawText = comNum.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                log.info("从.com-num提取到规模: raw={}, decoded={}", rawText, decoded);
                String scale = extractScale(decoded);
                if (scale != null) {
                    internship.setCompanyScale(scale);
                } else if (!decoded.isEmpty() && decoded.contains("人")) {
                    internship.setCompanyScale(decoded);
                }
            }
        }

        if (internship.getCompanyStage() == null) {
            Element comFinancing = doc.selectFirst(".com-financing");
            if (comFinancing != null) {
                String rawText = comFinancing.text().trim();
                String decoded = decodeFull(rawText, fontMap);
                log.info("从.com-financing提取到阶段: raw={}, decoded={}", rawText, decoded);
                String stage = extractStage(decoded);
                if (stage != null) {
                    internship.setCompanyStage(stage);
                } else if (!decoded.isEmpty()) {
                    internship.setCompanyStage(decoded);
                }
            }
        }

        // 策略2: 从 .com-detail 的直接子div按顺序提取（行业/规模/融资）
        Element comDetail = doc.selectFirst(".com-detail");
        if (comDetail != null && (internship.getCompanyIndustry() == null || internship.getCompanyScale() == null)) {
            Elements detailDivs = comDetail.select("> div");
            if (detailDivs.isEmpty()) {
                detailDivs = comDetail.children();
            }
            for (Element div : detailDivs) {
                String rawText = div.text().trim();
                String text = decodeFull(rawText, fontMap);
                if (text.isEmpty() || text.equals("<!---->")) continue;
                if (isCompanyName(text, internship.getCompanyName())) continue;
                if (isInvalidIndustry(text)) continue;

                if (internship.getCompanyIndustry() == null) {
                    String industry = extractIndustry(text);
                    if (industry != null) {
                        internship.setCompanyIndustry(industry);
                        log.debug("从com-detail div匹配到行业: {}", industry);
                        continue;
                    }
                }
                if (internship.getCompanyScale() == null) {
                    String scale = extractScale(text);
                    if (scale != null) {
                        internship.setCompanyScale(scale);
                        log.debug("从com-detail div匹配到规模: {}", scale);
                        continue;
                    }
                }
                if (internship.getCompanyStage() == null) {
                    String stage = extractStage(text);
                    if (stage != null) {
                        internship.setCompanyStage(stage);
                        log.debug("从com-detail div匹配到阶段: {}", stage);
                        continue;
                    }
                }
            }
        }

        // 策略3: 从script标签中提取嵌入的JSON数据
        parseFromScriptTags(doc, fontMap, internship);

        // 策略4: 从com_intro区域内容匹配
        Element comIntro = doc.selectFirst(".com_intro");
        if ((internship.getCompanyIndustry() == null || internship.getCompanyScale() == null) && comIntro != null) {
            Elements allTextElems = comIntro.select("span, p, a, div, li");
            for (Element elem : allTextElems) {
                String rawText = elem.text().trim();
                String text = decodeFull(rawText, fontMap);
                if (text.isEmpty()) continue;
                if (isCompanyName(text, internship.getCompanyName())) continue;
                if (isInvalidIndustry(text)) continue;

                if (internship.getCompanyScale() == null) {
                    String scale = extractScale(text);
                    if (scale != null) {
                        internship.setCompanyScale(scale);
                        log.debug("从com_intro文本匹配到规模: {}", scale);
                    }
                }
                if (internship.getCompanyStage() == null) {
                    String stage = extractStage(text);
                    if (stage != null) {
                        internship.setCompanyStage(stage);
                        log.debug("从com_intro文本匹配到阶段: {}", stage);
                    }
                }
                if (internship.getCompanyIndustry() == null) {
                    String industry = extractIndustry(text);
                    if (industry != null) {
                        internship.setCompanyIndustry(industry);
                        log.debug("从com_intro文本匹配到行业: {}", industry);
                    }
                }
                if (internship.getCompanyIndustry() != null && internship.getCompanyScale() != null && internship.getCompanyStage() != null) {
                    break;
                }
            }
        }

        // 策略5: 全页面扫描（最后手段）
        if (internship.getCompanyIndustry() == null || internship.getCompanyScale() == null) {
            Elements allElems = doc.select("span, div, p, a, li");
            for (Element elem : allElems) {
                String rawText = elem.text().trim();
                String text = decodeFull(rawText, fontMap);
                if (text.isEmpty() || text.length() > 50) continue;
                if (isCompanyName(text, internship.getCompanyName())) continue;
                if (isInvalidIndustry(text)) continue;

                if (internship.getCompanyScale() == null) {
                    String scale = extractScale(text);
                    if (scale != null) {
                        internship.setCompanyScale(scale);
                        log.debug("全页面扫描匹配到规模: {}", scale);
                    }
                }
                if (internship.getCompanyIndustry() == null) {
                    String industry = extractIndustry(text);
                    if (industry != null) {
                        internship.setCompanyIndustry(industry);
                        log.debug("全页面扫描匹配到行业: {}", industry);
                    }
                }
                if (internship.getCompanyStage() == null) {
                    String stage = extractStage(text);
                    if (stage != null) {
                        internship.setCompanyStage(stage);
                        log.debug("全页面扫描匹配到阶段: {}", stage);
                    }
                }
                if (internship.getCompanyIndustry() != null && internship.getCompanyScale() != null && internship.getCompanyStage() != null) {
                    break;
                }
            }
        }

        // 公司标签
        Element comTags = doc.selectFirst(".com-tags");
        if (comTags != null) {
            List<String> existingTags = internship.getTags();
            if (existingTags == null) existingTags = new ArrayList<>();
            for (Element tagDiv : comTags.select("> div")) {
                String tagText = decodeFull(tagDiv.text().trim(), fontMap);
                if (!tagText.isEmpty() && tagText.length() < 20 && !existingTags.contains(tagText)) {
                    existingTags.add(tagText);
                }
            }
            if (!existingTags.isEmpty()) {
                internship.setTags(existingTags);
            }
        }

        log.info("公司信息解析结果: industry={}, scale={}, stage={}",
                internship.getCompanyIndustry(), internship.getCompanyScale(), internship.getCompanyStage());
    }

    private boolean isInvalidIndustry(String text) {
        if (text == null) return true;
        if (text.contains("实习") || text.contains("僧") || text.contains("招聘")) return true;
        if (text.contains("职位") || text.contains("岗位") || text.contains("简历")) return true;
        if (text.contains("登录") || text.contains("注册") || text.contains("入口")) return true;
        if (text.contains("企业入口") || text.contains("导航") || text.contains("首页")) return true;
        if (text.matches(".*\\d+[-~]\\d+.*天.*") || text.matches(".*\\d+[-~]\\d+.*/天.*")) return true;
        if (text.matches(".*\\d+[-~]\\d+.*/周.*") || text.matches(".*\\d+[-~]\\d+.*/月.*")) return true;
        if (text.contains("/天") || text.contains("/周") || text.contains("/月")) return true;
        if (text.contains("元/") || text.contains("薪") || text.contains("工资")) return true;
        if (text.length() < 2 || text.length() > 30) return true;
        return false;
    }

    private void parseFromScriptTags(Document doc, Map<Character, Character> fontMap, Internship internship) {
        Elements scripts = doc.select("script");
        for (Element script : scripts) {
            String content = script.html();
            if (content.contains("__NUXT__") || content.contains("__INITIAL_STATE__") || content.contains("__DATA__")) {
                log.debug("找到可能包含数据的script标签: {}字符", content.length());
                try {
                    String decoded = decodeFull(content, fontMap);
                    if (internship.getCompanyIndustry() == null) {
                        Pattern industryPattern = Pattern.compile("(?:industry|com_class|行业)[\"':\\s]+[\"']([^\"']+)[\"']");
                        Matcher m = industryPattern.matcher(decoded);
                        if (m.find()) {
                            String industry = m.group(1).trim();
                            if (!industry.isEmpty() && industry.length() < 30) {
                                internship.setCompanyIndustry(industry);
                                log.debug("从script标签提取到行业: {}", industry);
                            }
                        }
                    }
                    if (internship.getCompanyScale() == null) {
                        Pattern scalePattern = Pattern.compile("(?:scale|com_num|规模)[\"':\\s]+[\"']([^\"']*\\d+[^\"']*人[^\"']*)[\"']");
                        Matcher m = scalePattern.matcher(decoded);
                        if (m.find()) {
                            String scale = m.group(1).trim();
                            if (!scale.isEmpty()) {
                                internship.setCompanyScale(scale);
                                log.debug("从script标签提取到规模: {}", scale);
                            }
                        }
                    }
                    if (internship.getCompanyStage() == null) {
                        Pattern stagePattern = Pattern.compile("(?:financing|com_financing|融资)[\"':\\s]+[\"']([^\"']+)[\"']");
                        Matcher m = stagePattern.matcher(decoded);
                        if (m.find()) {
                            String stage = m.group(1).trim();
                            if (!stage.isEmpty() && stage.length() < 20) {
                                internship.setCompanyStage(stage);
                                log.debug("从script标签提取到阶段: {}", stage);
                            }
                        }
                    }
                } catch (Exception e) {
                    log.debug("解析script标签数据失败: {}", e.getMessage());
                }
            }
        }
    }

    private boolean isCompanyName(String text, String companyName) {
        if (text == null || text.isEmpty()) return false;
        if (text.contains("/") && !text.contains("人") && text.length() < 30) return false;
        if (text.matches(".*\\d+[-~]\\d+人.*")) return false;
        if (text.matches(".*(未融资|天使轮|A轮|B轮|C轮|D轮|Pre-A|Pre-IPO|IPO|已上市|不需要融资|战略融资|A\\+轮|B\\+轮|C\\+轮).*")) return false;
        if (companyName != null && !companyName.isEmpty()) {
            if (text.equals(companyName)) return true;
            if (text.contains(companyName) || companyName.contains(text)) return true;
        }
        String suffixPattern = ".*(有限公司|有限责任公司|股份公司|集团|科技公司|网络公司|信息公司|咨询公司)$";
        if (text.matches(suffixPattern)) return true;
        return false;
    }

    private String extractIndustry(String text) {
        if (text == null || text.isEmpty()) return null;
        if (isInvalidIndustry(text)) return null;

        if (text.contains("/") && !text.contains("人") && !text.contains("天") && !text.contains("周")
                && !text.contains("月") && !text.contains("元") && text.length() >= 2 && text.length() <= 30) {
            return text.endsWith("/") ? text.substring(0, text.length() - 1) : text;
        }

        String[] industryKeywords = {
                "互联网", "金融", "教育", "医疗", "游戏", "电商", "房地产", "制造",
                "咨询", "广告", "传媒", "物流", "能源", "汽车", "通信", "半导体",
                "人工智能", "大数据", "云计算", "区块链", "物联网", "5G",
                "消费", "零售", "餐饮", "旅游", "文化", "法律", "会计",
                "软件", "硬件", "电子", "化工", "环保", "农业", "建筑",
                "财会", "投资", "经济", "贸易", "交通", "机械", "公关",
                "保险", "银行", "证券", "基金", "公关/会展", "广告/公关",
                "广告/传媒", "IT/互联网", "互联网/电商"
        };

        for (String keyword : industryKeywords) {
            if (text.contains(keyword)) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                        "([\\w/\\u4e00-\\u9fa5]*" + java.util.regex.Pattern.quote(keyword) + "[\\w/\\u4e00-\\u9fa5]*)"
                ).matcher(text);
                if (m.find()) {
                    String industry = m.group(1).trim();
                    if (industry.length() >= 2 && industry.length() <= 20) {
                        return industry;
                    }
                }
                return keyword;
            }
        }

        return null;
    }

    private String extractScale(String text) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(\\d+-\\d+人|\\d+人以上|\\d+人以下|\\d+人|少于\\d+人)"
        ).matcher(text);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }

    private String extractStage(String text) {
        String[] stageKeywords = {
                "未融资", "天使轮", "A轮", "B轮", "C轮", "D轮", "E轮", "F轮",
                "Pre-A轮", "Pre-B轮", "Pre-IPO", "IPO上市", "已上市",
                "不需要融资", "战略融资", "A+轮", "B+轮", "C+轮"
        };

        for (String keyword : stageKeywords) {
            if (text.contains(keyword)) {
                return keyword;
            }
        }
        return null;
    }

    private void parseSalary(String salaryText, Internship internship) {
        if (salaryText == null || salaryText.isEmpty()) return;

        if (salaryText.contains("面议")) {
            internship.setSalary("面议");
            return;
        }

        internship.setSalary(salaryText);

        Pattern numberPattern = Pattern.compile("(\\d+)\\s*[-~]\\s*(\\d+)");
        Matcher numberMatcher = numberPattern.matcher(salaryText);

        if (numberMatcher.find()) {
            try {
                int firstNum = Integer.parseInt(numberMatcher.group(1));
                int secondNum = Integer.parseInt(numberMatcher.group(2));
                internship.setSalaryMin(Math.min(firstNum, secondNum));
                internship.setSalaryMax(Math.max(firstNum, secondNum));
            } catch (NumberFormatException e) {
                log.warn("解析薪资数字失败: {}", salaryText);
            }
        } else {
            Pattern singleNumberPattern = Pattern.compile("(\\d+)");
            Matcher singleMatcher = singleNumberPattern.matcher(salaryText);
            if (singleMatcher.find()) {
                try {
                    int num = Integer.parseInt(singleMatcher.group(1));
                    internship.setSalaryMin(num);
                    internship.setSalaryMax(num);
                } catch (NumberFormatException e) {
                    log.warn("解析薪资数字失败: {}", salaryText);
                }
            }
        }
    }

    private void parseWorkDays(String text, Internship internship) {
        if (text == null || text.isEmpty()) return;
        String numStr = text.replaceAll("[^0-9]", "");
        if (!numStr.isEmpty()) {
            try {
                int day = Integer.parseInt(numStr);
                if (day > 0 && day <= 7) {
                    internship.setWorkDaysPerWeek(day);
                }
            } catch (NumberFormatException e) {
                // skip
            }
        }
    }

    private void parseInternshipMonths(String text, Internship internship) {
        if (text == null || text.isEmpty()) return;
        String numStr = text.replaceAll("[^0-9]", "");
        if (!numStr.isEmpty()) {
            try {
                int month = Integer.parseInt(numStr);
                if (month > 0 && month <= 36) {
                    internship.setInternshipMonths(month);
                }
            } catch (NumberFormatException e) {
                // skip
            }
        }
    }

    private void setCategoryFromTitle(Internship internship) {
        internship.setCategory(InternshipConstants.inferCategory(internship.getTitle()));
    }

    private Mono<Internship> saveInternship(Internship internship) {
        if (internship.getJobId() == null || internship.getJobId().isEmpty()) {
            internship.setJobId(java.util.UUID.randomUUID().toString());
        }

        Optional<Internship> existing = internshipRepository.findByJobId(internship.getJobId());
        if (existing.isPresent()) {
            Internship old = existing.get();
            internship.setId(old.getId());
            internship.setUpdateTime(LocalDateTime.now());
        }

        saveCompanyFromInternship(internship);

        return Mono.fromCallable(() -> internshipRepository.save(internship))
                .subscribeOn(Schedulers.boundedElastic());
    }

    private void saveCompanyFromInternship(Internship internship) {
        String companyName = internship.getCompanyName();
        if (companyName == null || companyName.isEmpty()) return;

        try {
            Optional<Company> existingCompany = companyRepository.findByName(companyName);
            Company company;
            if (existingCompany.isPresent()) {
                company = existingCompany.get();
                company.setUpdateTime(LocalDateTime.now());
                company.setJobCount((company.getJobCount() != null ? company.getJobCount() : 0) + 1);
                if (internship.getCompanyIndustry() != null && !internship.getCompanyIndustry().isEmpty()) {
                    company.setIndustry(internship.getCompanyIndustry());
                }
                if (internship.getCompanyScale() != null && !internship.getCompanyScale().isEmpty()) {
                    company.setScale(internship.getCompanyScale());
                }
                if (internship.getCompanyStage() != null && !internship.getCompanyStage().isEmpty()) {
                    company.setStage(internship.getCompanyStage());
                }
                if (internship.getCity() != null && !internship.getCity().isEmpty()
                        && (company.getLocation() == null || company.getLocation().isEmpty())) {
                    company.setLocation(internship.getCity());
                }
            } else {
                company = new Company();
                company.setCompanyId(java.util.UUID.randomUUID().toString());
                company.setName(companyName);
                company.setIndustry(internship.getCompanyIndustry());
                company.setScale(internship.getCompanyScale());
                company.setStage(internship.getCompanyStage());
                company.setLocation(internship.getCity());
                company.setJobCount(1);
                company.setCrawlTime(LocalDateTime.now());
            }
            company.setUpdateTime(LocalDateTime.now());
            companyRepository.save(company);
        } catch (Exception e) {
            log.warn("保存公司信息失败: {}", e.getMessage());
        }
    }

    public Mono<Void> crawlCompanyDetails(String companyId) {
        log.info("爬取公司详情: {}", companyId);
        return Mono.empty();
    }

    private String getRandomUserAgent() {
        String[] userAgents = {
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:121.0) Gecko/20100101 Firefox/121.0",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Safari/605.1.15"
        };
        return userAgents[random.nextInt(userAgents.length)];
    }

    public Map<String, Object> analyzePageStructure(String url) {
        Map<String, Object> result = new HashMap<>();
        try {
            String html = fetchPage(url).block(Duration.ofSeconds(30));
            if (html == null) {
                result.put("error", "无法获取页面");
                return result;
            }
            Document doc = Jsoup.parse(html);
            Map<Character, Character> fontMap = buildFontMapFromPage(html);

            StringBuilder sb = new StringBuilder();

            sb.append("=== 详情页公司信息区域 ===\n");
            String[] comSelectors = {".com_intro", ".com-detail", ".com-name", ".com-class", ".com-num", ".com-financing", ".com-tags"};
            for (String sel : comSelectors) {
                Element e = doc.selectFirst(sel);
                if (e != null) {
                    sb.append("✓ ").append(sel).append(" => ").append(e.outerHtml().substring(0, Math.min(e.outerHtml().length(), 500))).append("\n");
                } else {
                    sb.append("✗ ").append(sel).append(" => 未找到\n");
                }
            }

            sb.append("\n=== com_intro 完整HTML ===\n");
            Element comIntro = doc.selectFirst(".com_intro");
            if (comIntro != null) {
                sb.append(comIntro.outerHtml()).append("\n");
            } else {
                sb.append("未找到 .com_intro\n");
            }

            sb.append("\n=== 所有包含 'com' 的元素 ===\n");
            Elements comElems = doc.select("[class*=com]");
            for (Element elem : comElems) {
                sb.append("  tag=").append(elem.tagName()).append(", class=").append(elem.className())
                        .append(", text=").append(decodeFull(elem.text().trim(), fontMap)).append("\n");
            }

            sb.append("\n=== 包含规模信息的文本 ===\n");
            Elements textElems = doc.select("span, div, p, a, li");
            for (Element elem : textElems) {
                String text = decodeFull(elem.text().trim(), fontMap);
                if (text.matches(".*\\d+.*人.*") && text.length() < 30) {
                    sb.append("  class=").append(elem.className()).append(", tag=").append(elem.tagName())
                            .append(", text=").append(text).append("\n");
                }
            }

            sb.append("\n=== 包含行业信息的文本(含/) ===\n");
            for (Element elem : textElems) {
                String text = decodeFull(elem.text().trim(), fontMap);
                if (text.contains("/") && !text.contains("人") && !text.contains("天") && !text.contains("周") && text.length() < 30 && text.length() > 2) {
                    sb.append("  class=").append(elem.className()).append(", tag=").append(elem.tagName())
                            .append(", text=").append(text).append("\n");
                }
            }

            result.put("analysis", sb.toString());
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    public Map<String, Object> analyzeListPageStructure(String url) {
        Map<String, Object> result = new HashMap<>();
        try {
            String html = fetchPage(url).block(Duration.ofSeconds(30));
            if (html == null) {
                result.put("error", "无法获取页面");
                return result;
            }
            Document doc = Jsoup.parse(html);
            Map<Character, Character> fontMap = buildFontMapFromPage(html);

            StringBuilder sb = new StringBuilder();

            sb.append("=== 列表页职位卡片结构 ===\n");
            Elements items = doc.select(".intern-wrap.intern-item");
            sb.append("找到 ").append(items.size()).append(" 个 .intern-wrap.intern-item 卡片\n\n");

            if (!items.isEmpty()) {
                Element firstItem = items.first();
                sb.append("--- 第一个卡片HTML ---\n");
                sb.append(firstItem.outerHtml()).append("\n\n");
            }

            sb.append("=== 列表页行业/规模相关元素 ===\n");
            Elements allElems = doc.select("[class*='industry'], [class*='scale'], [class*='size'], [class*='com-'], [class*='company'], [class*='tag']");
            for (Element elem : allElems) {
                sb.append("  tag=").append(elem.tagName()).append(", class=").append(elem.className())
                        .append(", text=").append(decodeFull(elem.text().trim(), fontMap)).append("\n");
            }

            sb.append("\n=== 列表页包含规模信息的文本 ===\n");
            Elements textElems = doc.select("span, div, p, a, li");
            for (Element elem : textElems) {
                String text = decodeFull(elem.text().trim(), fontMap);
                if (text.matches(".*\\d+.*人.*") && text.length() < 30) {
                    sb.append("  class=").append(elem.className()).append(", tag=").append(elem.tagName())
                            .append(", text=").append(text).append("\n");
                }
            }

            sb.append("\n=== 列表页包含行业信息的文本(含/) ===\n");
            for (Element elem : textElems) {
                String text = decodeFull(elem.text().trim(), fontMap);
                if (text.contains("/") && !text.contains("人") && !text.contains("天") && !text.contains("周") && text.length() < 30 && text.length() > 2) {
                    sb.append("  class=").append(elem.className()).append(", tag=").append(elem.tagName())
                            .append(", text=").append(text).append("\n");
                }
            }

            result.put("analysis", sb.toString());
        } catch (Exception e) {
            result.put("error", e.getMessage());
        }
        return result;
    }
}
