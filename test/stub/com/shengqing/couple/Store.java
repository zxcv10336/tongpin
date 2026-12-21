package com.shengqing.couple;

/** 桌面端替身：只保留 Store.Ev 的字段，给 State 用（字段与真实 Store.Ev 一一对应）。 */
public class Store {
    public static class Ev {
        public String id;
        public long t;
        public String k;
        public String d;
        public String enc;
        public int up;
        public long seq;
    }
}
