package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.common.BusinessException;
import com.example.iot.dto.StatusChangeRequest;
import com.example.iot.entities.Device;
import com.example.iot.service.DeviceService;
import com.example.iot.vo.DeviceVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 设备接口。清单（带最新读数）、变更设备状态（管理员，走状态机）。
 */
@RestController
@RequestMapping("/api/device")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping("/list")
    public ApiResponse<List<DeviceVO>> list() {
        return ApiResponse.ok(deviceService.listWithLatest());
    }
    @PostMapping("/{deviceId}/status")
    public ApiResponse<Void> changeStatus(
            @PathVariable String deviceId,
            @RequestBody StatusChangeRequest req,
            @RequestAttribute("role") String role,
            @RequestAttribute("userId") Long userId,
            @RequestAttribute("username") String username,
            HttpServletRequest request) {

        if (!"ADMIN".equals(role)) {
            throw new BusinessException(403, "只有管理员可以修改设备状态");
        }

        deviceService.changeStatus(deviceId, req.getStatus(), req.getReason(),
                userId, username, request.getRemoteAddr());

        return ApiResponse.ok(null);
    }
}