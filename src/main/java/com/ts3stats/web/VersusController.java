package com.ts3stats.web;

import com.ts3stats.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class VersusController {

    private final StatsService statsService;

    @GetMapping("/versus")
    public String versus(@RequestParam(required = false) String uuid1,
                         @RequestParam(required = false) String uuid2,
                         Model model) {

        model.addAttribute("userList", statsService.getAllUsersSummary());

        if (uuid1 != null && uuid2 != null) {
            var data = statsService.getVersusStats(uuid1, uuid2);
            model.addAllAttributes(data);
        }
        return "versus";
    }
}