package com.xingxi.shousuiji;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Very small Chinese date/time parser for casual notes.
 * It only returns a future moment; unsupported or ambiguous text returns null.
 */
public final class TimeParser {
    private static final Pattern COLON_TIME =
            Pattern.compile("(?<!\\d)(\\d{1,2})\\s*[:：]\\s*(\\d{2})(?!\\d)");
    private static final Pattern DIAN_TIME = Pattern.compile(
            "(?<!\\d)"
                    + "(?:([0-9]{1,2})|([零〇一二两三四五六七八九十]{1,3}))\\s*点(?:钟)?"
                    + "(?:\\s*(半|一刻|三刻|整)|\\s*([0-9]{1,2})\\s*分?|\\s*([零〇一二两三四五六七八九十]{1,3})\\s*分?)?");

    private static final Pattern RELATIVE_DATE = Pattern.compile(
            "大后天|后天|明天|明日|今天|今日|明早|明晨|今早|今晨|明晚|今晚|今夜");
    private static final Pattern WEEKDAY_DATE = Pattern.compile(
            "(下|本|这|上)?\\s*(?:星期|礼拜|周)\\s*([一二三四五六日天1-7])");
    private static final Pattern MONTH_DAY = Pattern.compile(
            "(?:(\\d{4})\\s*年\\s*)?(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]?");
    private static final Pattern DASH_DATE = Pattern.compile(
            "(\\d{4})\\s*[-/]\\s*(\\d{1,2})\\s*[-/]\\s*(\\d{1,2})");

    private static final Pattern MODIFIER = Pattern.compile(
            "凌晨|清晨|早晨|早上|一早|上午|中午|午后|下午|傍晚|晚上|晚间|夜里|夜间|今夜|今晚|明晚|今早|明早|今晨|明晨");
    private static final Pattern NEXT_REJECT = Pattern.compile(
            "^(了|多|左右|前后|之间|建议|意见|要求|注意|说明|内容|原因|问题|事项|总结|好处|坏处|区别|原则|理由|体会|看法|想法|变化|感受|点儿|点)");
    private static final String PREFIX_REJECT = "有差快慢多少这那好再稍提第";
    private static final Pattern REPEAT = Pattern.compile("每天|每日|每晚|每早|每周|每月");

    private static final int MOD_NONE = 0;
    private static final int MOD_EARLY = 1;
    private static final int MOD_MORNING = 2;
    private static final int MOD_NOON = 3;
    private static final int MOD_AFTERNOON = 4;
    private static final int MOD_EVENING = 5;

    private TimeParser() {
    }

    private static class TimeHit {
        int start;
        int end;
        int hour;
        int minute;
        String hourToken;
        boolean chineseHour;
        boolean suffix;
    }

    private static class DateHit {
        LocalDate date;
        int start;
        int end;
        boolean weekdayBare;
        boolean noYear;
        boolean lateNightShifted;
        int modifier;
    }

    public static LocalDateTime parse(String text, LocalDateTime now) {
        if (text == null || text.trim().isEmpty()) return null;
        String s = text.replace('\u3000', ' ');
        if (REPEAT.matcher(s).find()) return null;

        TimeHit time = findTime(s);
        if (time == null) return null;

        DateHit dateHit = findDate(s, time.start, now);
        int modifier = modifierBefore(s, time.start);
        if (modifier == MOD_NONE && dateHit != null) modifier = dateHit.modifier;

        int hour = time.hour;
        int minute = time.minute;
        int addDays = 0;

        if (modifier == MOD_EARLY) {
            if (hour == 12) hour = 0;
        } else if (modifier == MOD_MORNING) {
            // 12 stays noon; 7..11 stay morning
        } else if (modifier == MOD_NOON) {
            if (hour >= 1 && hour <= 5) hour += 12;
        } else if (modifier == MOD_AFTERNOON) {
            if (hour >= 1 && hour <= 11) hour += 12;
        } else if (modifier == MOD_EVENING) {
            if (hour >= 1 && hour <= 11) hour += 12;
            else if (hour == 12) {
                hour = 0;
                addDays++;
            }
        } else {
            // No morning/afternoon word: early hours are treated as afternoon
            // during the day, and as early morning late at night.
            if (hour >= 1 && hour <= 6) {
                int nowHour = now.getHour();
                if (nowHour >= 5 && nowHour < 18) hour += 12;
            }
        }

        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;

        if (isAmbiguous(s, time, dateHit != null, modifier)) return null;

        LocalDateTime candidate;
        if (dateHit != null) {
            LocalDate d = dateHit.date;
            if (dateHit.noYear && d.atTime(hour, minute).plusDays(addDays).isBefore(now.minusDays(60))) {
                try {
                    d = d.plusYears(1);
                } catch (DateTimeException e) {
                    return null;
                }
            }
            candidate = d.atTime(hour, minute).plusDays(addDays);
            if (!candidate.isAfter(now)) {
                if (dateHit.weekdayBare) {
                    candidate = candidate.plusDays(7);
                } else if (dateHit.lateNightShifted) {
                    // 过了午夜，"明天八点"指的是今天八点。若今天这个时间
                    // 已经过去，就退回到字面上的明天，避免这条提醒直接丢失。
                    candidate = candidate.plusDays(1);
                } else {
                    return null;
                }
            }
        } else {
            candidate = now.toLocalDate().atTime(hour, minute).plusDays(addDays);
            if (!candidate.isAfter(now)) candidate = candidate.plusDays(1);
        }
        return candidate.isAfter(now) ? candidate : null;
    }

    private static boolean isAmbiguous(String s, TimeHit t, boolean hasDate, int modifier) {
        if (t.hour > 23 || t.hour < 0) return true;
        String before = s.substring(0, t.start).trim();
        char prev = before.isEmpty() ? ' ' : before.charAt(before.length() - 1);
        String after = s.substring(t.end);
        if (!after.isEmpty() && NEXT_REJECT.matcher(after).find()) return true;
        if (prev == '第') return true;

        boolean ambiguousHour = t.chineseHour
                && t.hourToken != null
                && (t.hourToken.equals("一") || t.hourToken.equals("两") || t.hourToken.equals("二"));
        if (ambiguousHour) {
            if (!t.suffix && modifier == MOD_NONE && !hasDate) return true;
            if (!t.suffix && PREFIX_REJECT.indexOf(prev) >= 0) return true;
        }
        return false;
    }

    private static TimeHit findTime(String s) {
        TimeHit best = null;
        Matcher colon = COLON_TIME.matcher(s);
        while (colon.find()) {
            int h = parseInt(colon.group(1));
            int m = parseInt(colon.group(2));
            if (h < 0 || h > 23 || m < 0 || m > 59) continue;
            TimeHit hit = new TimeHit();
            hit.start = colon.start();
            hit.end = colon.end();
            hit.hour = h;
            hit.minute = m;
            hit.hourToken = colon.group(1);
            hit.chineseHour = false;
            hit.suffix = true;
            if (best == null || hit.start < best.start) best = hit;
        }
        Matcher dian = DIAN_TIME.matcher(s);
        while (dian.find()) {
            String hourText = dian.group(1) != null ? dian.group(1) : dian.group(2);
            boolean chinese = dian.group(1) == null;
            int h = chinese ? cnToInt(hourText) : parseInt(hourText);
            int m = 0;
            boolean suffix = false;
            if (dian.group(3) != null) {
                suffix = true;
                String token = dian.group(3);
                if ("半".equals(token)) m = 30;
                else if ("一刻".equals(token)) m = 15;
                else if ("三刻".equals(token)) m = 45;
                else m = 0;
            } else if (dian.group(4) != null) {
                suffix = true;
                m = parseInt(dian.group(4));
            } else if (dian.group(5) != null) {
                suffix = true;
                m = cnToInt(dian.group(5));
            }
            if (h < 0 || h > 23 || m < 0 || m > 59) continue;
            TimeHit hit = new TimeHit();
            hit.start = dian.start();
            hit.end = dian.end();
            hit.hour = h;
            hit.minute = m;
            hit.hourToken = hourText;
            hit.chineseHour = chinese;
            hit.suffix = suffix;
            if (best == null || hit.start < best.start) best = hit;
        }
        return best;
    }

    private static DateHit findDate(String s, int timeStart, LocalDateTime now) {
        List<DateHit> hits = new ArrayList<>();
        LocalDate today = now.toLocalDate();
        boolean lateNight = now.getHour() < 4;

        Matcher rel = RELATIVE_DATE.matcher(s);
        while (rel.find()) {
            String w = rel.group();
            int offset;
            boolean lateShift = false;
            int modifier = MOD_NONE;
            if (w.startsWith("大后天")) {
                offset = 3;
            } else if (w.startsWith("后天")) {
                offset = 2;
            } else if (w.startsWith("明")) {
                // 凌晨0点到4点前，口语里的"明天"通常指刚到的今天。
                if (lateNight) {
                    offset = 0;
                    lateShift = true;
                } else {
                    offset = 1;
                }
            } else {
                offset = 0;
            }
            if (w.contains("早") || w.contains("晨")) modifier = MOD_MORNING;
            if (w.contains("晚") || w.contains("夜")) modifier = MOD_EVENING;
            DateHit hit = new DateHit();
            hit.date = today.plusDays(offset);
            hit.start = rel.start();
            hit.end = rel.end();
            hit.lateNightShifted = lateShift;
            hit.modifier = modifier;
            hits.add(hit);
        }

        Matcher week = WEEKDAY_DATE.matcher(s);
        while (week.find()) {
            String prefix = week.group(1);
            if ("上".equals(prefix)) continue;
            int target = parseWeekday(week.group(2));
            if (target < 1) continue;
            LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
            LocalDate d;
            boolean bare = prefix == null;
            if ("下".equals(prefix)) {
                d = monday.plusDays(7 + target - 1);
            } else if ("本".equals(prefix) || "这".equals(prefix)) {
                d = monday.plusDays(target - 1);
            } else {
                d = monday.plusDays(target - 1);
                if (d.isBefore(today)) d = d.plusDays(7);
            }
            DateHit hit = new DateHit();
            hit.date = d;
            hit.start = week.start();
            hit.end = week.end();
            // A weekday that has just passed is almost always meant as the
            // next one in casual notes ("本周五" written on Saturday).
            hit.weekdayBare = bare || "本".equals(prefix) || "这".equals(prefix);
            hits.add(hit);
        }

        Matcher md = MONTH_DAY.matcher(s);
        while (md.find()) {
            try {
                int year = md.group(1) != null ? parseInt(md.group(1)) : today.getYear();
                int month = parseInt(md.group(2));
                int day = parseInt(md.group(3));
                LocalDate d = LocalDate.of(year, month, day);
                DateHit hit = new DateHit();
                hit.date = d;
                hit.start = md.start();
                hit.end = md.end();
                hit.noYear = md.group(1) == null;
                hits.add(hit);
            } catch (Exception ignored) {
            }
        }

        Matcher dash = DASH_DATE.matcher(s);
        while (dash.find()) {
            try {
                int year = parseInt(dash.group(1));
                int month = parseInt(dash.group(2));
                int day = parseInt(dash.group(3));
                DateHit hit = new DateHit();
                hit.date = LocalDate.of(year, month, day);
                hit.start = dash.start();
                hit.end = dash.end();
                hits.add(hit);
            } catch (Exception ignored) {
            }
        }

        DateHit best = null;
        int bestDist = Integer.MAX_VALUE;
        for (DateHit hit : hits) {
            int dist;
            if (hit.end <= timeStart) {
                dist = timeStart - hit.end;
            } else if (hit.start >= timeStart) {
                dist = hit.start - timeStart + 1;
            } else {
                dist = 0;
            }
            if (dist < bestDist) {
                bestDist = dist;
                best = hit;
            }
        }
        return best;
    }

    private static int modifierBefore(String s, int timeStart) {
        int from = Math.max(0, timeStart - 20);
        Matcher m = MODIFIER.matcher(s);
        m.region(from, timeStart);
        int found = MOD_NONE;
        while (m.find()) {
            found = modifierOf(m.group());
        }
        return found;
    }

    private static int modifierOf(String w) {
        if ("凌晨".equals(w)) return MOD_EARLY;
        if (w.contains("上午") || w.contains("早") || w.contains("晨") || w.contains("清晨")) return MOD_MORNING;
        if ("中午".equals(w)) return MOD_NOON;
        if (w.contains("下午") || "午后".equals(w)) return MOD_AFTERNOON;
        if (w.contains("晚") || w.contains("夜") || "傍晚".equals(w)) return MOD_EVENING;
        return MOD_NONE;
    }

    private static int parseWeekday(String s) {
        if (s == null || s.isEmpty()) return -1;
        if ("日".equals(s) || "天".equals(s)) return 7;
        char c = s.charAt(0);
        if (c >= '1' && c <= '7') return c - '0';
        switch (c) {
            case '一': return 1;
            case '二': return 2;
            case '三': return 3;
            case '四': return 4;
            case '五': return 5;
            case '六': return 6;
            default: return -1;
        }
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return -1;
        }
    }

    private static int cnToInt(String s) {
        if (s == null || s.isEmpty()) return -1;
        int result = 0;
        int current = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int digit = cnDigit(c);
            if (digit >= 0) {
                current = (current < 0) ? digit : (current * 10 + digit);
            } else if (c == '十') {
                if (current < 0) current = 1;
                result += current * 10;
                current = -1;
            } else if (c == '百') {
                if (current < 0) current = 1;
                result += current * 100;
                current = -1;
            } else if (c == '零' || c == '〇') {
                // leading zero, ignore
            } else {
                return -1;
            }
        }
        if (current >= 0) result += current;
        return result;
    }

    private static int cnDigit(char c) {
        switch (c) {
            case '零': case '〇': return 0;
            case '一': return 1;
            case '二': case '两': return 2;
            case '三': return 3;
            case '四': return 4;
            case '五': return 5;
            case '六': return 6;
            case '七': return 7;
            case '八': return 8;
            case '九': return 9;
            default: return -1;
        }
    }
}
