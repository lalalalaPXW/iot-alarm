package com.example.iot.config;
import com.example.iot.entities.SysUser;
import com.example.iot.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
/**
 * 启动时的数据初始化（建默认账号 / 设备等），只在数据为空时执行。
 */
@Component
public class DataInitializer implements CommandLineRunner {
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    public DataInitializer(SysUserMapper sysUserMapper, PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
    }
    private void createUser(String username, String rawPassword, String role) {
        SysUser u = new SysUser();
        u.setSysName(username);
        u.setSysPassword(passwordEncoder.encode(rawPassword));
        u.setRole(role);
        u.setEnabled(true);
        sysUserMapper.insert(u);
    }
    @Override
    public void run(String... args) throws Exception {
        Long h = sysUserMapper.selectCount(null);
        if(h == 0){
            createUser("admin", "admin123", "ADMIN");
            createUser("viewer", "viewer123", "VIEWER");
        }
    }
}
