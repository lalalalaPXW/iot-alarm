package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.service.OverviewService;
import com.example.iot.vo.OverviewVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 概览接口。大屏顶部那五个数字的口径都在这里。
 */
@RestController
@RequestMapping("/api")
public class OverviewController {
    @Autowired
    private OverviewService overviewService;
    @GetMapping("/overview")
    public ApiResponse<OverviewVO> getOverview(@RequestParam(required = false) String date){
        return ApiResponse.ok(overviewService.getOverview(date));
    }
}
