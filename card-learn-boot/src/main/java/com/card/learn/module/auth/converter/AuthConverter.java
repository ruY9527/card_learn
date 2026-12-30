package com.card.learn.module.auth.converter;

import com.card.learn.module.auth.model.vo.LoginUserInfoVO;
import com.card.learn.module.system.model.entity.SysUser;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 统一认证模块对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring")
public interface AuthConverter {

    AuthConverter INSTANCE = Mappers.getMapper(AuthConverter.class);

    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "menus", ignore = true)
    LoginUserInfoVO toLoginUserInfoVO(SysUser user);

    @Mapping(target = "username", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "menus", ignore = true)
    @Mapping(target = "nickname", expression = "java(user.getNickname() != null ? user.getNickname() : user.getUsername())")
    LoginUserInfoVO toMiniLoginUserInfoVO(SysUser user);
}
