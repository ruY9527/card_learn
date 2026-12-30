package com.card.learn.module.system.converter;

import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.model.vo.UserVO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 系统用户模块对象转换器（MapStruct 编译期生成，自动剥离 password 等敏感字段）
 */
@Mapper(componentModel = "spring")
public interface SystemUserConverter {

    SystemUserConverter INSTANCE = Mappers.getMapper(SystemUserConverter.class);

    UserVO toUserVO(SysUser user);

    List<UserVO> toUserVOList(List<SysUser> users);
}
