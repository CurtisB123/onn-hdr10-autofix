import java.lang.reflect.Method;

public class HdrControl {

    public static void main(String[] args) throws Exception {

        Class<?> cls = Class.forName(
            "com.droidlogic.app.SystemControlManager"
        );

        Object manager = cls.getMethod("getInstance").invoke(null);

        if (args.length == 0 || args[0].equals("status")) {

            read(cls, manager, "getHdrPriority");
            read(cls, manager, "getHdrStrategy");
            read(cls, manager, "getDolbyVisionType");
            read(cls, manager, "GetSourceHdrType");

        } else if (args[0].equals("priority")) {

            if (args.length == 2) {

                String value = args[1];

                if (!value.equals("268435456") &&
                    !value.equals("268435472") &&
                    !value.equals("268435536")) {
                    throw new IllegalArgumentException(
                        "Unsupported HDR priority"
                    );
                }

                read(cls, manager, "getHdrPriority");

                Method method = cls.getMethod(
                    "setHdrPriority", String.class
                );

                System.out.println(
                    "Result: " + method.invoke(manager, value)
                );
            }

            read(cls, manager, "getHdrPriority");

        } else {
            System.out.println("Usage: status | priority [value]");
        }
    }

    private static void read(
        Class<?> cls, Object manager, String name
    ) {
        try {
            Object result = cls.getMethod(name).invoke(manager);
            System.out.println(name + ": " + result);
        } catch (Exception e) {
            System.out.println(name + ": " + e);
        }
    }
}
