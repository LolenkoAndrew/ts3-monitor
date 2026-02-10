package com.ts3stats.web;

import com.ts3stats.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

@Controller
@RequiredArgsConstructor
public class GraphController {

    private final StatsService statsService;

    @GetMapping("/graph")
    public String graphPage() {
        return "graph";
    }

    @GetMapping("/api/graph-data")
    @ResponseBody
    public Map<String, Object> getGraphData() {
        return statsService.getGraphData();
    }
}