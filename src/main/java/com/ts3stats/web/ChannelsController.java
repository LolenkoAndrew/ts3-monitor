package com.ts3stats.web;

import com.ts3stats.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class ChannelsController {

    private final StatsService statsService;

    @GetMapping("/channels")
    public String channels(Model model) {
        model.addAttribute("channels", statsService.getChannelStats());
        return "channels";
    }
}