package org.onn.hdr10autofix;

public class DiagnosticsTest {
    private static void check(boolean result,String message){if(!result)throw new AssertionError(message);}
    public static void main(String[] args){
        String base="device=jarvis2\nfirmware=15640252\nservice=Running\npolicy=1\nconversion=1\npriority=268435456\n";
        Diagnostics bad=new Diagnostics(base+"source=HDR10 FORMAT_SDR\noutput=SDR\nsupport=0\nsuccess=3\nfailure=1\n---LOG---\noutput=misleading\n");
        check(bad.canRecover(),"supported running");
        check(bad.diagnosis().contains("Possible HDR10"),"fault");
        check("SDR".equals(bad.outputLabel()),"log cannot override fields");
        check("3".equals(bad.get("success")),"counts");
        check("output=misleading".equals(bad.logs),"logs");
        Diagnostics good=new Diagnostics(base+"source=HDR10 FORMAT_HDR10\noutput=HDR10-GAMMA_ST2084\nsupport=13\n---LOG---\n");
        check("HDR10".equals(good.outputLabel()),"HDR10 label");
        check(good.diagnosis().startsWith("No known"),"healthy");
        Diagnostics disabled=new Diagnostics(base.replace("Running","Disabled")+"output=DolbyVision-Std\n");
        check(!disabled.canRecover(),"disabled");
        check("Dolby Vision".equals(disabled.outputLabel()),"DV label");
        check(!new Diagnostics("").canRecover(),"unavailable");
        check("Unavailable".equals(new Diagnostics("").get("success")),"missing counts");
        check("HDR10-AutoFix_1970-01-01_00-00-00-000_UTC.txt".equals(Diagnostics.exportName(0)),"UTC filename");
        check(!Diagnostics.exportName(0).equals(Diagnostics.exportName(1)),"millisecond timestamp");
        check("4:2:0 · 10-bit".equals(new Diagnostics(base+"link=420,10bit\n").linkLabel()),"HDMI link");
        check("On".equals(good.matchRangeLabel()),"match range");
        check("Unknown".equals(new Diagnostics("").matchRangeLabel()),"missing match range");
        System.out.println("Diagnostics tests passed");
    }
}
