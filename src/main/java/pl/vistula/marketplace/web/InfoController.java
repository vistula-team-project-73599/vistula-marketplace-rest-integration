package pl.vistula.marketplace.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** GET /api/info: identifies this application (part of API-CONTRACT.md). */
@RestController
public class InfoController {

    @GetMapping("/api/info")
    public Map<String, String> info() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("studentId", "73599");
        info.put("applicationName", "Vistula Marketplace 73599");
        info.put("version", "1.0.0");
        info.put("partnerStudentId", "74169");
        return info;
    }
}
