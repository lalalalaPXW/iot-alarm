package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表的 Mapper。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
    
}
