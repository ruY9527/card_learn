package com.card.learn.module.system.model.vo;

import com.card.learn.module.system.model.entity.SysRole;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户详情VO（包含角色信息）
 */
@Data
public class UserDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private UserVO user;
    private List<SysRole> roles;
}
