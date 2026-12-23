package com.shengqing.couple;

/** 男方端。三个应用共用同一把钥匙与房间，所以天生就是一对，不需要配对码。 */
public final class Cfg {
    public static final String ROLE = "m";
    public static final String LABEL = "他";
    public static final boolean ADMIN = false;
    public static final String KEY = Secrets.KEY;
    public static final String TOKEN = Secrets.TOKEN;
    public static final String DEFAULT_URL = Secrets.SUPA_URL;
    public static final String DEFAULT_KEY = Secrets.SUPA_KEY;
    private Cfg() {}
}
