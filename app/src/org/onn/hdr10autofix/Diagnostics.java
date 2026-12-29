package org.onn.hdr10autofix;
import java.util.HashMap;
import java.util.Map;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

final class Diagnostics {
    private final Map<String,String> fields = new HashMap<>();
    final String logs;
    Diagnostics(String raw) {
        String[] sections = raw.replace("\r", "").split("(?m)^---LOG---\\n", 2);
        for (String line : sections[0].split("\n")) {
            int equals = line.indexOf('=');
            if (equals > 0) fields.put(line.substring(0, equals), line.substring(equals + 1).trim());
        }
        logs = sections.length == 2 ? sections[1].trim() : "";
    }
    String get(String key) {
        String value = fields.get(key);
        return value == null || value.isEmpty() ? "Unavailable" : value;
    }
    boolean canRecover() {
        return "jarvis2".equals(get("device")) && "15640252".equals(get("firmware"))
            && "Running".equals(get("service"));
    }
    String outputLabel() {
        String output = get("output");
        if (output.startsWith("HDR10-GAMMA_ST2084")) return "HDR10";
        if (output.startsWith("DolbyVision")) return "Dolby Vision";
        return output;
    }
    String sourceLabel() {
        String source = get("source");
        if (source.startsWith("HDR10 ")) return "HDR10";
        if (source.startsWith("NONE ")) return "No video";
        if (source.startsWith("DOVI ") || source.startsWith("DV ")) return "Dolby Vision";
        return source;
    }
    static String exportName(long millis) {
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS",Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return "HDR10-AutoFix_"+format.format(new Date(millis))+"_UTC.txt";
    }
    String linkLabel() {
        String link=get("link");
        if(link.matches("(420|422|444),[0-9]+bit"))
            return link.charAt(0)+":"+link.charAt(1)+":"+link.charAt(2)+" · "+link.substring(4).replace("bit","-bit");
        if(link.matches("(?i)rgb,[0-9]+bit"))return "RGB · "+link.substring(4).replace("bit","-bit");
        return link;
    }
    String matchRangeLabel() {
        if("Unavailable".equals(get("policy"))||"Unavailable".equals(get("conversion")))return "Unknown";
        return "1".equals(get("policy"))&&"1".equals(get("conversion"))?"On":"Off";
    }
    String diagnosis() {
        if (!canRecover()) return "Monitor is not confirmed running.";
        if (!"1".equals(get("policy")) || !"1".equals(get("conversion")))
            return "Match dynamic range is not active.";
        if (!"268435456".equals(get("priority"))) return "HDR priority differs from the supported setting.";
        String source = get("source");
        if ("SDR".equals(get("output")) && "0".equals(get("support"))
            && (source.equals("HDR10 FORMAT_SDR") || source.equals("HDR10 FORMAT_INVALID")))
            return "Possible HDR10 transition fault.";
        if ("Unavailable".equals(get("output")) || "Unavailable".equals(source)
            || "Unavailable".equals(get("support"))) return "Display information is incomplete.";
        return "No known HDR10 fault detected.";
    }
}
