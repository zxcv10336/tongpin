package com.shengqing.couple;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class Fmt {
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private Fmt() {}

    public static String ago(long t) {
        long d = System.currentTimeMillis() - t;
        if (d < 60000) return "刚刚";
        if (d < 3600000) return (d / 60000) + " 分钟前";
        if (d < 86400000L) return (d / 3600000) + " 小时前";
        LocalDate ld = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate();
        return ld.getMonthValue() + "月" + ld.getDayOfMonth() + "日";
    }

    public static String hm(long t) {
        return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalTime().format(HM);
    }

    public static String md(String isoDate) {
        LocalDate d = State.parse(isoDate);
        if (d == null) return isoDate;
        return d.getMonthValue() + "月" + d.getDayOfMonth() + "日";
    }
}
