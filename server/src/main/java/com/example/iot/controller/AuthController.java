package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.dto.LoginRequest;
import com.example.iot.dto.RegisterRequest;
import com.example.iot.service.AuthService;
import com.example.iot.vo.UserVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口。登录、注册、登出、当前用户；会话由 Spring Session + Redis 承载。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    public AuthController(AuthService authService) {
        this.authService = authService;
    }
    @PostMapping("/login")
    public ApiResponse<UserVO> login(@RequestBody LoginRequest dto, HttpSession session) {
        UserVO vo  = authService.login(dto.getUsername(), dto.getPassword());
        if(vo != null) {
            session.setAttribute("username", vo.getUsername());
            session.setAttribute("userId", vo.getId());
            session.setAttribute("role", vo.getRole());
            return ApiResponse.ok(vo);
        }
        return ApiResponse.fail(401, "用户名或密码错误");
    }

    /** 注册：注册完直接登录 */
    @PostMapping("/register")
    public ApiResponse<UserVO> register(@RequestBody RegisterRequest dto, HttpSession session) {
        UserVO vo = authService.register(dto.getUsername(), dto.getPassword(), dto.getRole());
        session.setAttribute("username", vo.getUsername());
        session.setAttribute("userId", vo.getId());
        session.setAttribute("role", vo.getRole());
        return ApiResponse.ok(vo);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpSession session) {
        session.invalidate();
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserVO> me(@RequestAttribute("userId") Long userId){
        UserVO vo =authService.getById(userId);
        if(vo != null) {
            return ApiResponse.ok(vo);
        }
        return ApiResponse.fail(401, "用户名不存在或已禁用");
    }
}