package com.ai.engineered.totalfaq.controller;

import com.ai.engineered.totalfaq.dtos.TotalFaqRequest;
import com.ai.engineered.totalfaq.dtos.TotalFaqResponse;
import com.ai.engineered.totalfaq.service.TotalFaqService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController()
public class TotalFaqController {

    private final TotalFaqService totalFaqService;

    public TotalFaqController(TotalFaqService totalFaqService) {
        this.totalFaqService = totalFaqService;
    }

    @PostMapping("/api/v1/totalFaq")
    public TotalFaqResponse getTotalFaqV2(@RequestBody TotalFaqRequest totalFaqRequest) {
        return totalFaqService.retrieveAnswer(totalFaqRequest);
    }
}
