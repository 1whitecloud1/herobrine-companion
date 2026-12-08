package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** One explicitly stated construction plan. Questions, guesses and negated plans are not evidence. */
public record DesktopBuildPlan(String subject, String statement, boolean library) {
    private static final Pattern CHINESE = Pattern.compile("^我(?:想|打算|准备|计划)(?:要)?(?:建造|建|盖|造)(?:一?[个座间栋幢])?([\\p{IsHan}a-zA-Z0-9 ]{1,24})$");
    private static final Pattern ENGLISH = Pattern.compile("^i (?:want|plan|intend|am planning) to build (?:a |an |the )?([a-z0-9][a-z0-9 -]{0,35})$");
    private static final Pattern UNCERTAIN = Pattern.compile("[？?]|如果|假如|也许|可能|不想|不打算|不要|不建|但|不过|取消|放弃|算了|或者|还是|吗$|(?:\\b(?:if|maybe|might|not|or|but|cancel)\\b)", Pattern.CASE_INSENSITIVE);

    public static DesktopBuildPlan stated(String text) {
        String exact = normalize(text);
        if (UNCERTAIN.matcher(exact).find()) return null;
        String intent = exact.split("[，,；;]", 2)[0].strip();
        var chinese = CHINESE.matcher(intent);
        var english = ENGLISH.matcher(intent);
        String subject = chinese.matches() ? chinese.group(1).strip() : english.matches() ? english.group(1).strip() : "";
        if (subject.isBlank()) return null;
        return new DesktopBuildPlan(subject, text.strip(), subject.contains("图书馆") || subject.equals("library"));
    }

    public boolean endedBy(String text) {
        String exact = normalize(text);
        if (Set.of("取消这个建造计划", "取消建造计划", "不建了", "这个建造计划完成了", "cancel the building plan", "cancel this building plan").contains(exact)) return true;
        return Set.of("不建" + subject + "了", subject + "不建了", subject + "建好了", subject + "已经完成了",
                "我建好了" + subject, "我刚完成了" + subject, "cancel the " + subject + " plan", "i finished the " + subject,
                "i just finished the " + subject, "i completed the " + subject).contains(exact);
    }

    private static String normalize(String text) { return text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replaceAll("[。.!！]+$", ""); }
}
