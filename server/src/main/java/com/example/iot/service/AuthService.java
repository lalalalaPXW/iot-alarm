package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.iot.common.BusinessException;
import com.example.iot.entities.SysUser;
import com.example.iot.mapper.SysUserMapper;
import com.example.iot.vo.UserVO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;




/**
 * 认证业务。登录校验（BCrypt 比对）、注册（用户名查重 + 加密落库）。
 */
@Service
public class AuthService {
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    public AuthService(SysUserMapper sysUserMapper, PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
    }
    public UserVO login(String username, String rawPassword) {
         QueryWrapper<SysUser> users =new QueryWrapper<SysUser>().eq("sys_name", username);
         SysUser idx = sysUserMapper.selectOne(users);
         if(idx == null) {
             return null;
         }
        if(!passwordEncoder.matches(rawPassword, idx.getSysPassword())){
            return null;
        }
        if (!idx.isEnabled()){
            return null;
        }
        UserVO vo = new UserVO();
        vo.setId(idx.getId());
        vo.setUsername(idx.getSysName());
        vo.setRole(idx.getRole());
        return vo;
    }
    public UserVO getById(Long userId){
        SysUser sysUser = sysUserMapper.selectById(userId);
        if(sysUser == null||!sysUser.isEnabled()) {
            return null;
        }
        UserVO vo = new UserVO();
        vo.setId(sysUser.getId());
        vo.setUsername(sysUser.getSysName());
        vo.setRole(sysUser.getRole());
        return vo;
    }

    /**
     * 注册
     * 用户名 3-20 位，密码至少 6 位；role 只接受 VIEWER / ADMIN，默认 VIEWER
     */
    public UserVO register(String username, String rawPassword, String role) {
        if (username == null || username.trim().length() < 3 || username.trim().length() > 20) {
            throw new BusinessException(400, "用户名要 3-20 个字符");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BusinessException(400, "密码至少 6 位");
        }
        String name = username.trim();
        Long exists = sysUserMapper.selectCount(new QueryWrapper<SysUser>().eq("sys_name", name));
        if (exists != null && exists > 0) {
            throw new BusinessException(409, "这个用户名已经被注册了");
        }

        String r = (role == null || role.isBlank()) ? "VIEWER" : role.toUpperCase();
        if (!"VIEWER".equals(r) && !"ADMIN".equals(r)) {
            r = "VIEWER";
        }

        SysUser user = new SysUser();
        user.setSysName(name);
        user.setSysPassword(passwordEncoder.encode(rawPassword));
        user.setRole(r);
        user.setEnabled(true);
        sysUserMapper.insert(user);

        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getSysName());
        vo.setRole(user.getRole());
        return vo;
    }
}
