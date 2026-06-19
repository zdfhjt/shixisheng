package com.example.shixiseng.common;

import java.util.Arrays;
import java.util.List;

public final class InternshipConstants {

    private InternshipConstants() {}

    public static final List<String> INDUSTRIES = Arrays.asList(
            "互联网", "电子商务", "金融", "教育", "游戏", "人工智能", "企业服务"
    );

    public static final List<String> SCALES = Arrays.asList(
            "0-20人", "20-99人", "100-499人", "500-999人", "1000-9999人", "10000人以上"
    );

    public static final List<String> STAGES = Arrays.asList(
            "未融资", "天使轮", "A轮", "B轮", "C轮", "D轮及以上", "上市公司", "不需要融资"
    );

    public static final List<String> CATEGORIES = Arrays.asList(
            "技术", "产品", "设计", "运营", "市场", "销售", "职能", "金融"
    );

    public static final List<String> CITIES = Arrays.asList(
            "北京", "上海", "广州", "深圳", "杭州", "成都", "武汉", "南京", "西安", "苏州"
    );

    public static final List<String> COMPANIES = Arrays.asList(
            "字节跳动", "阿里巴巴", "腾讯", "百度", "美团", "京东", "滴滴", "网易",
            "小米", "华为", "快手", "拼多多", "哔哩哔哩", "知乎", "小红书"
    );

    public static final List<String> TAGS = Arrays.asList(
            "Java", "Python", "前端", "后端", "算法", "数据分析", "产品经理",
            "UI设计", "运营", "新媒体", "人力资源", "财务", "JavaScript", "Go"
    );

    public static final List<String> JOB_TITLES = Arrays.asList(
            "Java开发实习生", "前端开发实习生", "产品经理实习生", "数据分析实习生",
            "UI设计实习生", "运营实习生", "算法实习生", "测试开发实习生",
            "人力资源实习生", "市场营销实习生", "财务实习生", "Java后端实习生",
            "Python开发实习生", "Go开发实习生", "新媒体运营实习生"
    );

    /**
     * 根据职位标题推断分类
     */
    public static String inferCategory(String title) {
        if (title == null) return "其他";

        String lower = title.toLowerCase();
        if (lower.contains("java") || lower.contains("python") || lower.contains("前端") ||
                lower.contains("后端") || lower.contains("开发") || lower.contains("算法") ||
                lower.contains("测试") || lower.contains("运维") || lower.contains("php") ||
                lower.contains("go") || lower.contains("c++") || lower.contains("数据")) {
            return "技术";
        } else if (lower.contains("产品") || lower.contains("pm") || lower.contains("策划")) {
            return "产品";
        } else if (lower.contains("设计") || lower.contains("ui") || lower.contains("ux") ||
                lower.contains("美术") || lower.contains("视觉")) {
            return "设计";
        } else if (lower.contains("运营") || lower.contains("新媒体") || lower.contains("内容")) {
            return "运营";
        } else if (lower.contains("市场") || lower.contains("销售") || lower.contains("商务") ||
                lower.contains("bd")) {
            return "市场";
        } else if (lower.contains("人力") || lower.contains("hr") || lower.contains("行政") ||
                lower.contains("财务") || lower.contains("法务")) {
            return "职能";
        } else {
            return "其他";
        }
    }
}
