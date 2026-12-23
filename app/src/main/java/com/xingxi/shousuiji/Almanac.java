package com.xingxi.shousuiji;

import com.nlf.calendar.Lunar;
import com.nlf.calendar.Solar;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 本地农历、黄历宜忌、节气和节日信息；不联网，依赖内置 lunar-java (MIT)。 */
final class Almanac {
    private static final Set<String> OTHER_DAYS = new HashSet<>(Arrays.asList(
            "护士节", "全国防灾减灾日", "中国医师节", "国家公祭日", "全国法制宣传日",
            "中国抗日战争胜利纪念日", "光棍节", "中国农民丰收节",
            "世界地球日", "世界读书日", "世界环境日", "世界无烟日", "世界艾滋病日",
            "世界红十字日", "世界水日", "世界气象日", "世界卫生日", "世界知识产权日",
            "世界旅游日", "世界粮食日", "世界残疾人日", "世界人权日", "国际博物馆日",
            "世界野生动植物日", "世界动物日", "世界人口日", "国际和平日"
    ));

    static final class Info {
        boolean ok;
        String lunar = "";
        String yearZodiac = "";
        String festivals = "";
        List<String> yi = new ArrayList<>();
        List<String> ji = new ArrayList<>();
    }

    private Almanac() {
    }

    static Info of(LocalDate date) {
        Info info = new Info();
        try {
            Solar solar = Solar.fromYmd(date.getYear(), date.getMonthValue(), date.getDayOfMonth());
            Lunar lunar = solar.getLunar();
            if (L10n.isEnglish()) {
                int month = lunar.getMonth();
                info.lunar = (month < 0 ? "Leap lunar month " + (-month)
                        : "Lunar month " + month) + ", day " + lunar.getDay();
                info.yearZodiac = "";
                info.festivals = "";
                info.ok = true;
                return info;
            }
            info.lunar = "农历" + lunar.getMonthInChinese() + "月" + lunar.getDayInChinese();
            info.yearZodiac = lunar.getYearInGanZhi() + "年（" + lunar.getYearShengXiao() + "）";
            LinkedHashSet<String> raw = new LinkedHashSet<>();
            addAll(raw, lunar.getFestivals());
            addAll(raw, lunar.getOtherFestivals());
            addOne(raw, lunar.getJieQi());
            addAll(raw, solar.getFestivals());
            if (solar.getOtherFestivals() != null) {
                for (String name : solar.getOtherFestivals()) {
                    if (OTHER_DAYS.contains(name)) addOne(raw, name);
                }
            }
            if (isEaster(date)) addOne(raw, "复活节");
            LinkedHashSet<String> names = new LinkedHashSet<>();
            for (String name : raw) {
                String clean = normalize(name);
                if (!clean.isEmpty()) names.add(clean);
            }
            StringBuilder joined = new StringBuilder();
            for (String name : names) {
                if (joined.length() > 0) joined.append(" · ");
                joined.append(name);
            }
            info.festivals = joined.toString();
            if (lunar.getDayYi() != null) info.yi.addAll(lunar.getDayYi());
            if (lunar.getDayJi() != null) info.ji.addAll(lunar.getDayJi());
            info.ok = true;
        } catch (Throwable ignored) {
            info.ok = false;
        }
        return info;
    }

    private static void addAll(Set<String> out, List<String> values) {
        if (values == null) return;
        for (String value : values) addOne(out, value);
    }

    private static void addOne(Set<String> out, String value) {
        if (value == null) return;
        String clean = normalize(value);
        if (!clean.isEmpty()) out.add(clean);
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String clean = value.trim();
        if ("元旦节".equals(clean)) return "元旦";
        if ("万圣节前夜".equals(clean)) return "万圣节";
        return clean;
    }

    /** Gregorian Easter Sunday (Meeus/Jones/Butcher). */
    private static boolean isEaster(LocalDate date) {
        int y = date.getYear();
        int a = y % 19;
        int b = y / 100;
        int c = y % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return date.getMonthValue() == month && date.getDayOfMonth() == day;
    }
}
