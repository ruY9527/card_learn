package com.card.learn.module.community.converter;

import com.card.learn.module.community.model.entity.BizCardReply;
import com.card.learn.module.community.model.entity.BizStudyGroup;
import com.card.learn.module.community.model.vo.GroupPresenceVO;
import com.card.learn.module.community.model.vo.ReplyVO;
import com.card.learn.module.community.model.vo.StudyGroupVO;
import com.card.learn.module.community.support.StudyGroupPresenceSupport;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 社区与研友自习室模块对象转换器（MapStruct 编译期生成）
 */
@Mapper(componentModel = "spring")
public interface CommunityConverter {

    CommunityConverter INSTANCE = Mappers.getMapper(CommunityConverter.class);

    @Mapping(target = "joined", source = "joined")
    StudyGroupVO toStudyGroupVO(BizStudyGroup group, boolean joined);

    @Mapping(target = "userNickname", source = "resolvedNickname")
    @Mapping(target = "hasMoreChildren", constant = "false")
    ReplyVO toReplyVO(BizCardReply reply, String resolvedNickname);

    @Mapping(target = "userId", source = "record.userId")
    @Mapping(target = "subjectId", source = "record.subjectId")
    @Mapping(target = "nickname", source = "nickname")
    @Mapping(target = "avatar", source = "avatar")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "plannedMinutes", source = "plannedMinutes")
    @Mapping(target = "remainingMinutes", source = "remainingMinutes")
    @Mapping(target = "cheerCount", source = "cheerCount")
    GroupPresenceVO.FocusMemberVO toFocusMemberVO(
            StudyGroupPresenceSupport.PresenceRecord record,
            String nickname,
            String avatar,
            String status,
            int plannedMinutes,
            int remainingMinutes,
            int cheerCount);
}
