package com.shengqing.couple;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** 把事件日志重放成界面需要的状态。 */
public class State {

    public static class Person {
        public String dev;
        public String name = "";
        public int mood = -1;
        public String moodTxt = "";
        public long moodAt = 0;
    }

    public LinkedHashMap<String, Person> people = new LinkedHashMap<>();
    public ArrayList<Store.Ev> notes = new ArrayList<>();
    public LinkedHashMap<String, JSONObject> wishes = new LinkedHashMap<>();
    public LinkedHashMap<String, JSONObject> annivs = new LinkedHashMap<>();
    /** 每个人最近一次上传的手机使用快照。 */
    public LinkedHashMap<String, JSONObject> uses = new LinkedHashMap<>();
    /** 每个人最近一次上传的已发短信快照。 */
    public LinkedHashMap<String, JSONObject> smses = new LinkedHashMap<>();
    /** 每个人最近一次上报的位置。 */
    public LinkedHashMap<String, JSONObject> locs = new LinkedHashMap<>();
    /** 每个人上传过的全部位置点，新的在前（管理端用来算今日轨迹范围）。 */
    public LinkedHashMap<String, ArrayList<JSONObject>> locHist = new LinkedHashMap<>();
    /** 每个人最近上报的手机状态（权限、电量、后台抓取）。 */
    public LinkedHashMap<String, JSONObject> stats = new LinkedHashMap<>();
    /** 每个人最近收到的通知，新的在前。 */
    public LinkedHashMap<String, ArrayList<JSONObject>> notis = new LinkedHashMap<>();
    public String start = "";

    public static final String[] MOOD_E = {"☀️", "🌤", "🌧", "🥰", "😴", "😤", "🥲", "🤒", "🌙"};
    public static final String[] MOOD_L = {"晴朗", "平静", "低落", "想你", "疲惫", "烦躁", "委屈", "不适", "失眠"};

    public static State derive(List<Store.Ev> evs) {
        State s = new State();
        List<Store.Ev> notesTmp = new ArrayList<>();
        java.util.HashSet<String> dels = new java.util.HashSet<>();
        for (Store.Ev e : evs) {
            if (e.d == null) continue;
            JSONObject o;
            try {
                o = new JSONObject(e.d);
            } catch (Exception ex) {
                continue;
            }
            String k = e.k == null ? "" : e.k;
            switch (k) {
                case "who": {
                    Person p = s.person(o.optString("dev"));
                    String n = o.optString("name");
                    if (n.length() > 0) p.name = n;
                    break;
                }
                case "mood": {
                    Person p = s.person(o.optString("dev"));
                    p.mood = o.optInt("m", -1);
                    p.moodTxt = o.optString("t", "");
                    p.moodAt = e.t;
                    break;
                }
                case "note": {
                    if (o.optString("x", "").length() > 0 || o.optString("img", "").length() > 0) notesTmp.add(e);
                    break;
                }
                case "wish": {
                    s.wishes.put(o.optString("id"), o);
                    break;
                }
                case "anniv": {
                    s.annivs.put(o.optString("id"), o);
                    break;
                }
                case "pair": {
                    String st = o.optString("start", "");
                    if (st.length() > 0) s.start = st;
                    break;
                }
                case "use":
                    s.uses.put(o.optString("dev"), o);
                    break;
                case "stat":
                    s.stats.put(o.optString("dev"), o);
                    break;
                case "sms":
                    s.smses.put(o.optString("dev"), o);
                    break;
                case "loc": {
                    String dv = o.optString("dev");
                    s.locs.put(dv, o);
                    ArrayList<JSONObject> hist = s.locHist.get(dv);
                    if (hist == null) {
                        hist = new ArrayList<>();
                        s.locHist.put(dv, hist);
                    }
                    hist.add(0, o);
                    while (hist.size() > 400) hist.remove(hist.size() - 1);
                    break;
                }
                case "noti": {
                    String dev = o.optString("dev");
                    ArrayList<JSONObject> l = s.notis.get(dev);
                    if (l == null) {
                        l = new ArrayList<>();
                        s.notis.put(dev, l);
                    }
                    l.add(0, o);
                    while (l.size() > 200) l.remove(l.size() - 1);
                    break;
                }
                case "del": {
                    String did = o.optString("id");
                    dels.add(did);
                    s.wishes.remove(did);
                    s.annivs.remove(did);
                    break;
                }
                default:
                    break;
            }
        }
        for (int i = notesTmp.size() - 1; i >= 0; i--) {
            if (dels.contains(notesTmp.get(i).id)) continue;
            s.notes.add(notesTmp.get(i));
        }
        return s;
    }

    public Person person(String dev) {
        Person p = people.get(dev);
        if (p == null) {
            p = new Person();
            p.dev = dev;
            people.put(dev, p);
        }
        return p;
    }

    public String nameOf(String dev) {
        Person p = people.get(dev);
        if (p != null && p.name.length() > 0) return p.name;
        if ("m".equals(dev)) return "他";
        if ("f".equals(dev)) return "她";
        if ("admin".equals(dev)) return "管理";
        return "TA";
    }

    public JSONObject nextAnniv() {
        JSONObject best = null;
        long bestD = Long.MAX_VALUE;
        for (JSONObject a : annivs.values()) {
            LocalDate d = nextOccurrence(a);
            if (d == null) continue;
            long dd = ChronoUnit.DAYS.between(LocalDate.now(), d);
            if (dd < bestD) {
                bestD = dd;
                best = a;
            }
        }
        return best;
    }

    public static LocalDate nextOccurrence(JSONObject a) {
        LocalDate base = parse(a.optString("date"));
        if (base == null) return null;
        boolean yearly = a.optBoolean("y", true);
        LocalDate today = LocalDate.now();
        if (!yearly) return base;
        LocalDate cur;
        try {
            cur = LocalDate.of(today.getYear(), base.getMonthValue(), base.getDayOfMonth());
        } catch (Exception e) {
            return null;
        }
        while (cur.isBefore(today)) cur = cur.plusYears(1);
        return cur;
    }

    public static LocalDate parse(String s) {
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            return null;
        }
    }

    public static String today() {
        return LocalDate.now().toString();
    }
}
