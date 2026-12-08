package com.abhishek;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InfoController {

    @GetMapping("/api/info")
    public Map<String, Object> info() throws Exception {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("pod", InetAddress.getLocalHost().getHostName());
        info.put("version", System.getenv().getOrDefault("APP_VERSION", "1.0.0"));
        info.put("java", System.getProperty("java.version"));
        info.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        return info;
    }
}
