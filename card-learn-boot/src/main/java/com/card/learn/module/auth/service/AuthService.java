package com.card.learn.module.auth.service;

import com.card.learn.module.auth.model.dto.DeleteAccountDTO;
import com.card.learn.module.auth.model.dto.LoginDTO;
import com.card.learn.module.auth.model.dto.UpdateProfileDTO;
import com.card.learn.module.auth.model.vo.LoginVO;

/**
 * 统一认证服务
 */
public interface AuthService {

    /**
     * 管理端/通用登录（支持用户名或邮箱，返回角色与菜单）
     */
    LoginVO login(LoginDTO loginDTO);

    /**
     * 小程序用户登录
     */
    LoginVO miniLogin(LoginDTO loginDTO);

    /**
     * 注销当前登录账号
     */
    void deleteAccount(String username, DeleteAccountDTO dto);

    /**
     * 更新当前登录用户个人信息
     */
    void updateProfile(String username, UpdateProfileDTO dto);

    /**
     * 登出并拉黑 Token
     */
    void logout(String authorizationHeader);
}
