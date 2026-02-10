package com.ts3stats.web;

import com.ts3stats.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class GeoController {

    private final StatsService statsService;

    @GetMapping("/geo")
    public String geo(Model model) {
        model.addAttribute("geoData", statsService.getGeoData());
        return "geo";
    }

    @GetMapping("/heatmap")
    public String heatmap(Model model) {
        model.addAttribute("heatmapData", statsService.getHeatmapData());
        return "heatmap";
    }
}