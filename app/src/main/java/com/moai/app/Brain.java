package com.moai.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * moai 1.0 - the model.
 *
 * A compact generative language model that runs entirely on the phone:
 *   - an n-gram Markov layer (how words follow each other)
 *   - a supervised Q/A memory (explicit lessons)
 *   - a keyword association layer
 *   - a profile memory (your name, your age, facts about you)
 *
 * Sampling honours temperature and top_p just like a large transformer.
 * The model itself is a single JSON file (assets/moai_base.json) that the
 * app simply loads and runs - all inference happens on the device.
 */
public class Brain {

    public static final String MODEL_NAME = "moai";
    public static final String MODEL_VERSION = "1.0";
    public static final int ORDER = 3;

    public String name = "";
    public String age = "";

    public double temperature = 0.8;
    public double topP = 0.9;
    public int maxTokens = 60;
    public String systemPrompt = "انت moai 1.0، مساعد شخصي فضولي وودود يتعلم من صاحبه.";

    public boolean voiceOn = true;
    public boolean effectsOn = true;

    public List<QA> qa = new ArrayList<QA>();
    public Map<String, List<String>> keywords = new LinkedHashMap<String, List<String>>();
    public Map<String, Map<String, Integer>> ngrams = new LinkedHashMap<String, Map<String, Integer>>();
    public Map<String, Integer> starters = new LinkedHashMap<String, Integer>();
    public List<String> facts = new ArrayList<String>();

    private final Random rnd = new Random();

    public static class QA {
        public String q = "";
        public String a = "";
        public int w = 1;
    }

    // ------------------------------------------------------------------
    // text utilities
    // ------------------------------------------------------------------

    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ') {
                c = 'ا';
            } else if (c == 'ة') {
                c = 'ه';
            } else if (c == 'ى') {
                c = 'ي';
            } else if (c == 'ؤ') {
                c = 'و';
            } else if (c == 'ئ') {
                c = 'ي';
            } else if (c == 'ـ') {
                continue;
            } else if (c >= 'ً' && c <= 'ْ') {
                continue;
            }
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(' ');
            }
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    public static List<String> tokens(String s) {
        String n = normalize(s);
        if (n.isEmpty()) return new ArrayList<String>();
        return new ArrayList<String>(Arrays.asList(n.split(" ")));
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // inference
    // ------------------------------------------------------------------

    public String respond(String raw) {
        String in = normalize(raw);
        if (in.isEmpty()) return pick(fallbackIdle());

        // 1) supervised memory
        QA best = null;
        int bestScore = -1;
        for (QA item : qa) {
            int sc = score(in, normalize(item.q)) + item.w;
            if (sc > bestScore) {
                bestScore = sc;
                best = item;
            }
        }
        if (best != null && bestScore >= 3) {
            return vary(best.a);
        }

        // 2) profile
        String prof = profileAnswer(in);
        if (prof != null) return prof;

        // 3) keywords (matched on whole tokens only)
        String spaced = " " + in + " ";
        for (Map.Entry<String, List<String>> e : keywords.entrySet()) {
            if (e.getValue() == null || e.getValue().isEmpty()) continue;
            String key = " " + e.getKey() + " ";
            if (spaced.contains(key)) {
                return pick(e.getValue());
            }
        }

        // 4) greetings
        if (isGreeting(in)) return greetingReply();

        // 5) generative layer
        String gen = generate(in);
        if (gen != null && gen.length() > 1) return gen;

        return pick(fallbackIdle());
    }

    private int score(String a, String b) {
        if (a.equals(b)) return 100;
        if (b.isEmpty()) return 0;
        Set<String> sa = new HashSet<String>(Arrays.asList(a.split(" ")));
        Set<String> sb = new HashSet<String>(Arrays.asList(b.split(" ")));
        sa.retainAll(sb);
        int common = sa.size();
        if (common == 0 && (a.contains(b) || b.contains(a))) common = 2;
        return common;
    }

    private String profileAnswer(String in) {
        boolean asksName = in.contains("اسمك") || in.contains("من انت") || in.contains("مين انت")
                || in.contains("شنو اسمك") || in.contains("وش اسمك") || in.contains("ما اسمك");
        boolean asksAge = in.contains("عمرك") || in.contains("كم عمر") || in.contains("سنك")
                || in.contains("عمركي");
        boolean asksCreator = in.contains("صنعني") || in.contains("اخترعني") || in.contains("طورك")
                || in.contains("مطورك") || in.contains("مين صنع") || in.contains("مين طور");
        boolean asksWhat = in.contains("ايش تسوي") || in.contains("وش تسوي") || in.contains("ماذا تفعل")
                || in.contains("ايش تقدر") || in.contains("قدراتك") || in.contains("شنو تسوي")
                || in.contains("كيف استخدمك") || in.contains("ايش تسوي");
        boolean asksModel = in.contains("موديل") || in.contains("نموذج") || in.contains("اصدار")
                || in.contains("نسخه") || in.contains("version");

        if (asksCreator) {
            return "صنعني صاحبي، وسمّاني moai 1.0 — نموذج محلي يعيش في جوالك ويعمل دون انترنت.";
        }
        if (asksModel) {
            return "أنا " + MODEL_NAME + " " + MODEL_VERSION + " — نموذج لغوي إحصائي صغير يعمل بالكامل على جهازك.";
        }
        if (asksName) {
            if (!name.isEmpty()) {
                return "اسمي moai 1.0، واسمك " + name + " — أعرفك من أول يوم.";
            }
            return "اسمي moai 1.0. وما عرفتك بعد، لو سميت لي اسمك لحفظته.";
        }
        if (asksAge) {
            if (!age.isEmpty()) {
                return "عمرك " + age + " سنة، وأنا في إصدار " + MODEL_VERSION + " — صغير لكن سريع.";
            }
            return "إصداري " + MODEL_VERSION + "، أما عمرك فما قلته لي بعد.";
        }
        if (asksWhat) {
            return "أدردش معك، أذكرك باسمك وعمرك، وأجيب من النموذج الجاهز. تقدر تعدّل عشوائيتي وطولي من الإعدادات.";
        }
        return null;
    }

    private boolean isGreeting(String in) {
        String[] g = {"السلام عليكم", "سلام عليكم", "مرحبا", "هلا", "اهلا", "أهلا", "صباح الخير",
                "صباح النور", "مساء الخير", "مساء النور", "هاي", "هلا والله", "السلام",
                "hello", "hi", "hey"};
        for (String s : g) {
            if (in.contains(s)) return true;
        }
        return false;
    }

    private String greetingReply() {
        List<String> list = new ArrayList<String>();
        String n = name.isEmpty() ? "" : " يا " + name;
        list.add("أهلاً وسهلاً" + n + " 👋 كيف أقدر أخدمك اليوم؟");
        list.add("هلا هلا" + n + "! قل لي وش تحتاج، وأنا معك.");
        list.add("مساء الخير" + n + " — جاهز، تفضل.");
        list.add("يا هلا! وش أخبارك اليوم؟");
        return pick(list);
    }

    private List<String> fallbackIdle() {
        List<String> list = new ArrayList<String>();
        list.add("ما وجدت جواباً لهذا في النموذج بعد، لكن سجّلته في ذاكرتي.");
        list.add("سؤال جديد عليّ — أعد صياغته أو اسألني بشكل ثاني.");
        list.add("ما أعرفه عن هذا الموضوع يكفي بعد، جرّب سؤالاً آخر.");
        if (!name.isEmpty()) {
            list.add(name + "، شريدة عليّ أكثر؟");
        }
        return list;
    }

    // ------------------------------------------------------------------
    // generative layer
    // ------------------------------------------------------------------

    private String generate(String in) {
        List<String> toks = tokens(in);
        if (toks.isEmpty()) return null;

        LinkedList<String> ctx = new LinkedList<String>();
        int start = Math.max(0, toks.size() - (ORDER - 1));
        for (int i = start; i < toks.size(); i++) ctx.add(toks.get(i));

        List<String> out = new ArrayList<String>();
        for (int step = 0; step < maxTokens; step++) {
            String key = join(ctx);
            Map<String, Integer> dist = ngrams.get(key);
            if (dist == null || dist.isEmpty()) break;
            String next = sample(dist);
            if (next == null) break;
            if (next.equals("<eos>")) break;
            out.add(next);
            ctx.add(next);
            if (ctx.size() > ORDER - 1) ctx.removeFirst();
        }

        if (out.isEmpty()) {
            String last = toks.get(toks.size() - 1);
            Map<String, Integer> d = ngrams.get(last);
            if (d != null && !d.isEmpty()) {
                String next = sample(d);
                if (next != null && !next.equals("<eos>")) out.add(next);
            }
        }
        if (out.isEmpty()) return null;

        String s = join(out).trim();
        if (s.length() < 2) return null;
        return s;
    }

    /** temperature + nucleus (top_p) sampling over the next-token distribution. */
    private String sample(Map<String, Integer> dist) {
        double t = Math.max(0.05, temperature);
        int n = dist.size();
        List<String> keys = new ArrayList<String>(n);
        List<Double> w = new ArrayList<Double>(n);
        double sum = 0.0;
        for (Map.Entry<String, Integer> e : dist.entrySet()) {
            double p = Math.pow(Math.max(1, e.getValue()), 1.0 / t);
            keys.add(e.getKey());
            w.add(p);
            sum += p;
        }
        if (sum <= 0.0) return null;

        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> Double.compare(w.get(b), w.get(a)));

        double cum = 0.0;
        boolean[] keep = new boolean[n];
        double p = Math.max(0.01, Math.min(1.0, topP));
        for (int i : idx) {
            cum += w.get(i) / sum;
            keep[i] = true;
            if (cum >= p) break;
        }

        double tot = 0.0;
        for (int i = 0; i < n; i++) if (keep[i]) tot += w.get(i);
        if (tot <= 0.0) return keys.get(idx[0]);

        double r = rnd.nextDouble() * tot;
        for (int i = 0; i < n; i++) {
            if (!keep[i]) continue;
            r -= w.get(i);
            if (r <= 0.0) return keys.get(i);
        }
        return keys.get(idx[0]);
    }

    private String vary(String s) {
        if (s == null) return "";
        s = s.replace("{name}", name == null ? "" : name);
        if (age != null && !age.isEmpty()) {
            s = s.replace("{age}", age);
        } else {
            s = s.replace("{age}", MODEL_VERSION);
        }
        return s.trim();
    }

    // ------------------------------------------------------------------
    // JSON
    // ------------------------------------------------------------------

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
        o.put("model", MODEL_NAME);
        o.put("version", MODEL_VERSION);
        o.put("order", ORDER);
        o.put("name", name);
        o.put("age", age);
        o.put("temperature", temperature);
        o.put("top_p", topP);
        o.put("max_tokens", maxTokens);
        o.put("system_prompt", systemPrompt);
        o.put("voice_on", voiceOn);
        o.put("effects_on", effectsOn);

        JSONArray qaArr = new JSONArray();
        for (QA item : qa) {
            JSONObject j = new JSONObject();
            j.put("q", item.q);
            j.put("a", item.a);
            j.put("w", item.w);
            qaArr.put(j);
        }
        o.put("qa", qaArr);

        JSONObject kw = new JSONObject();
        for (Map.Entry<String, List<String>> e : keywords.entrySet()) {
            kw.put(e.getKey(), new JSONArray(e.getValue()));
        }
        o.put("keywords", kw);

        JSONObject ng = new JSONObject();
        for (Map.Entry<String, Map<String, Integer>> e : ngrams.entrySet()) {
            JSONObject d = new JSONObject();
            for (Map.Entry<String, Integer> x : e.getValue().entrySet()) {
                d.put(x.getKey(), x.getValue());
            }
            ng.put(e.getKey(), d);
        }
        o.put("ngrams", ng);

        JSONObject st = new JSONObject();
        for (Map.Entry<String, Integer> e : starters.entrySet()) {
            st.put(e.getKey(), e.getValue());
        }
        o.put("starters", st);

        o.put("facts", new JSONArray(facts));
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
        return o;
    }

    public static Brain fromJson(JSONObject o) {
        Brain b = new Brain();
        if (o.has("name")) b.name = o.optString("name", "");
        if (o.has("age")) b.age = o.optString("age", "");
        if (o.has("temperature")) b.temperature = o.optDouble("temperature", 0.8);
        if (o.has("top_p")) b.topP = o.optDouble("top_p", 0.9);
        if (o.has("max_tokens")) b.maxTokens = o.optInt("max_tokens", 60);
        if (o.has("system_prompt")) b.systemPrompt = o.optString("system_prompt", b.systemPrompt);
        if (o.has("voice_on")) b.voiceOn = o.optBoolean("voice_on", true);
        if (o.has("effects_on")) b.effectsOn = o.optBoolean("effects_on", true);

        JSONArray qaArr = o.optJSONArray("qa");
        if (qaArr != null) {
            for (int i = 0; i < qaArr.length(); i++) {
                JSONObject j = qaArr.optJSONObject(i);
                if (j == null) continue;
                QA item = new QA();
                item.q = j.optString("q", "");
                item.a = j.optString("a", "");
                item.w = j.optInt("w", 1);
                if (!item.q.isEmpty() && !item.a.isEmpty()) b.qa.add(item);
            }
        }

        JSONObject kw = o.optJSONObject("keywords");
        if (kw != null) {
            JSONArray keys = kw.names();
            if (keys != null) {
                for (int i = 0; i < keys.length(); i++) {
                    String k = keys.optString(i);
                    JSONArray arr = kw.optJSONArray(k);
                    List<String> vals = new ArrayList<String>();
                    if (arr != null) {
                        for (int j = 0; j < arr.length(); j++) {
                            String v = arr.optString(j, "");
                            if (!v.isEmpty()) vals.add(v);
                        }
                    }
                    if (!k.isEmpty() && !vals.isEmpty()) b.keywords.put(k, vals);
                }
            }
        }

        JSONObject ng = o.optJSONObject("ngrams");
        if (ng != null) {
            JSONArray keys = ng.names();
            if (keys != null) {
                for (int i = 0; i < keys.length(); i++) {
                    String k = keys.optString(i);
                    JSONObject d = ng.optJSONObject(k);
                    Map<String, Integer> dist = new LinkedHashMap<String, Integer>();
                    if (d != null) {
                        JSONArray dn = d.names();
                        if (dn != null) {
                            for (int j = 0; j < dn.length(); j++) {
                                String tok = dn.optString(j);
                                dist.put(tok, d.optInt(tok, 0));
                            }
                        }
                    }
                    if (!k.isEmpty() && !dist.isEmpty()) b.ngrams.put(k, dist);
                }
            }
        }

        JSONObject st = o.optJSONObject("starters");
        if (st != null) {
            JSONArray sn = st.names();
            if (sn != null) {
                for (int i = 0; i < sn.length(); i++) {
                    String k = sn.optString(i);
                    b.starters.put(k, st.optInt(k, 0));
                }
            }
        }

        JSONArray facts = o.optJSONArray("facts");
        if (facts != null) {
            for (int i = 0; i < facts.length(); i++) {
                String f = facts.optString(i, "");
                if (!f.isEmpty()) b.facts.add(f);
            }
        }
        return b;
    }

    public String stats() {
        return "الدروس: " + qa.size()
                + "  ·  الكلمات: " + keywords.size()
                + "  ·  سياقات النموذج: " + ngrams.size()
                + "  ·  حقائق: " + facts.size();
    }

    private String pick(List<String> list) {
        if (list == null || list.isEmpty()) return "";
        return list.get(rnd.nextInt(list.size()));
    }
}
