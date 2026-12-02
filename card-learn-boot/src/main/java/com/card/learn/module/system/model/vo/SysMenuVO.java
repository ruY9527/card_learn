package com.card.learn.module.system.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 菜单VO（字段与 SysMenu 实体完全一致，仅用于对外返回）
 */
@Data
public class SysMenuVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long menuId;

    private String menuName;

    private Long parentId;

    private Integer orderNum;

    private String path;

    private String component;

    private String perms;

    private String menuType;

    private String icon;

    private String hidden;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private List<SysMenuVO> children;

    private Long createBy;

    private Long updateBy;
}
