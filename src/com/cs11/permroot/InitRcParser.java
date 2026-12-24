package com.cs11.permroot;

import java.util.ArrayList;
import java.util.List;

/**
 * 只读解析 /init*.rc，列出以 shell 脚本为命令的 service 及其触发条件。
 *
 * <p>纯 Java 实现，不依赖 Android API，便于用真实设备的 init rc 做离线测试。
 * 解析本身完全只读，结果用于诊断展示以及受限候选开机脚本的目标匹配。
 */
public final class InitRcParser {

    private InitRcParser() {
    }

    public static final class Service {
        public final String name;
        public final String scriptPath;
        public String user;
        public String className;
        public boolean disabled;
        public boolean oneshot;
        public String seclabel;
        public final List<String> triggers = new ArrayList<String>();
        public boolean bootCandidate;

        Service(String name, String scriptPath, String user, String className,
                boolean disabled, boolean oneshot, String seclabel) {
            this.name = name;
            this.scriptPath = scriptPath;
            this.user = user;
            this.className = className;
            this.disabled = disabled;
            this.oneshot = oneshot;
            this.seclabel = seclabel;
        }

        public boolean isRootUser() {
            return user == null || user.length() == 0 || "root".equals(user);
        }

        public boolean hasPropertyTrigger() {
            for (String trigger : triggers) {
                if (trigger.startsWith("on property:")) return true;
            }
            return false;
        }
    }

    private static final class Trigger {
        final String on;
        final String type;
        final String target;

        Trigger(String on, String type, String target) {
            this.on = on;
            this.type = type;
            this.target = target;
        }
    }

    public static List<Service> parse(String text) {
        List<Service> services = new ArrayList<Service>();
        List<Trigger> triggers = new ArrayList<Trigger>();
        Service current = null;
        String currentOn = null;
        boolean inService = false;
        boolean inOn = false;

        if (text == null) return services;

        String[] lines = text.split("\n");
        for (String raw : lines) {
            String line = raw;
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            String trimmed = line.trim();
            if (trimmed.length() == 0 || trimmed.startsWith("#")) continue;

            if (trimmed.startsWith("service ")) {
                String[] tok = trimmed.split("\\s+");
                current = null;
                inService = false;
                inOn = false;
                currentOn = null;
                if (tok.length >= 3) {
                    String script = findScriptPath(tok);
                    if (script != null) {
                        current = new Service(tok[1], script, "root", "", false, false, "");
                        services.add(current);
                        inService = true;
                    }
                }
                continue;
            }

            if (trimmed.startsWith("on ")) {
                currentOn = trimmed.substring(3).trim();
                inOn = true;
                inService = false;
                current = null;
                continue;
            }

            if (inService && current != null) {
                String[] tok = trimmed.split("\\s+");
                if (tok.length == 0) continue;
                if ("user".equals(tok[0]) && tok.length >= 2) {
                    current.user = tok[1];
                } else if ("class".equals(tok[0]) && tok.length >= 2) {
                    current.className = tok[1];
                } else if ("disabled".equals(tok[0])) {
                    current.disabled = true;
                } else if ("oneshot".equals(tok[0])) {
                    current.oneshot = true;
                } else if ("seclabel".equals(tok[0]) && tok.length >= 2) {
                    current.seclabel = tok[1];
                }
            } else if (inOn && currentOn != null) {
                String[] tok = trimmed.split("\\s+");
                if (tok.length >= 2) {
                    if ("start".equals(tok[0])) {
                        triggers.add(new Trigger(currentOn, "start", tok[1]));
                    } else if ("class_start".equals(tok[0])) {
                        triggers.add(new Trigger(currentOn, "class_start", tok[1]));
                    }
                }
            }
        }

        for (Service service : services) {
            for (Trigger trigger : triggers) {
                String textTrigger = null;
                if ("start".equals(trigger.type) && service.name.equals(trigger.target)) {
                    textTrigger = "on " + trigger.on + " (start)";
                } else if ("class_start".equals(trigger.type)
                        && service.className.length() > 0
                        && !service.disabled
                        && service.className.equals(trigger.target)) {
                    textTrigger = "on " + trigger.on + " (class_start " + trigger.target + ")";
                }
                if (textTrigger != null && !service.triggers.contains(textTrigger)) {
                    service.triggers.add(textTrigger);
                }
            }
            boolean bootClass = ("main".equals(service.className) || "core".equals(service.className))
                    && !service.disabled;
            boolean bootProperty = false;
            for (String trigger : service.triggers) {
                if (trigger.startsWith("on boot ")
                        || trigger.startsWith("on property:dev.bootcomplete=1")
                        || trigger.startsWith("on property:sys.boot_completed=1")) {
                    bootProperty = true;
                    break;
                }
            }
            service.bootCandidate = service.isRootUser() && (bootClass || bootProperty);
        }
        return services;
    }

    private static String findScriptPath(String[] tokens) {
        // service <name> <command> [args...]
        for (int i = 2; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.startsWith("/") && token.endsWith(".sh")) {
                return token;
            }
        }
        return null;
    }
}
