<#
.SYNOPSIS
    Phase 3 包结构迁移脚本（幂等）。
.DESCRIPTION
    按业务域把 com.card.learn.{common,config,filter,util,controller,service,mapper,entity,dto,vo}
    迁移到 com.card.learn.{common,infrastructure,module.*} 结构，并同步改写：
      - 每个 java 文件的 package 声明
      - 全项目 java 文件的 import（含 4 个通配符 import 的处理）
      - 缺失 import 自动补全（按类名引用补齐迁移后全限定名）
      - resources/mapper/*.xml 的 namespace / resultType / resultMap type / parameterType 全限定名
      - XML 文件按域移入 resources/mapper/<domain>/
    脚本可重复执行：已迁移的类保持原位，仅重写引用。
#>
param(
    [string[]]$Groups = @('base', 'system', 'auth', 'content', 'incentive', 'learning', 'community', 'report', 'ai'),
    [switch]$SkipXml
)

$ErrorActionPreference = 'Stop'
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

$root = 'D:\coding\github_self\card_learn\card-learn-boot'
$javaBase = Join-Path $root 'src\main\java\com\card\learn'
$xmlBase = Join-Path $root 'src\main\resources\mapper'

$groupMap = [ordered]@{}

$groupMap['base'] = @{
    'AppConstants' = 'com.card.learn.common.constant'
    'AppMessages' = 'com.card.learn.common.constant'
    'BusinessException' = 'com.card.learn.common.exception'
    'GlobalExceptionHandler' = 'com.card.learn.common.exception'
    'Result' = 'com.card.learn.common.model'
    'ResultCode' = 'com.card.learn.common.model'
    'PageQueryDTO' = 'com.card.learn.common.model'
    'PageResultVO' = 'com.card.learn.common.model'
    'IdParseUtil' = 'com.card.learn.common.util'
    'CaptchaUtil' = 'com.card.learn.common.util'
    'DateTimeParseUtil' = 'com.card.learn.common.util'
    'LevelExpUtil' = 'com.card.learn.common.util'
    'AsyncThreadPoolConfig' = 'com.card.learn.infrastructure.config'
    'CorsConfig' = 'com.card.learn.infrastructure.config'
    'Knife4jConfig' = 'com.card.learn.infrastructure.config'
    'MailConfig' = 'com.card.learn.infrastructure.config'
    'MyBatisPlusConfig' = 'com.card.learn.infrastructure.config'
    'RedisConfig' = 'com.card.learn.infrastructure.config'
    'SecurityConfig' = 'com.card.learn.infrastructure.config'
    'MyMetaObjectHandler' = 'com.card.learn.infrastructure.mybatis'
    'JwtUtil' = 'com.card.learn.infrastructure.security'
    'JwtAuthenticationFilter' = 'com.card.learn.infrastructure.security'
    'JwtAuthenticationEntryPoint' = 'com.card.learn.infrastructure.security'
    'SecurityUtils' = 'com.card.learn.infrastructure.security'
    'RequestLogAspect' = 'com.card.learn.infrastructure.aop'
    'IEmailService' = 'com.card.learn.infrastructure.mail'
    'EmailServiceImpl' = 'com.card.learn.infrastructure.mail'
}

$groupMap['system'] = @{
    'SysUserController' = 'com.card.learn.module.system.controller'
    'SysRoleController' = 'com.card.learn.module.system.controller'
    'SysMenuController' = 'com.card.learn.module.system.controller'
    'SysConfigController' = 'com.card.learn.module.system.controller'
    'SysOperLogController' = 'com.card.learn.module.system.controller'
    'SysRequestLogController' = 'com.card.learn.module.system.controller'
    'ISysUserService' = 'com.card.learn.module.system.service'
    'ISysRoleService' = 'com.card.learn.module.system.service'
    'ISysMenuService' = 'com.card.learn.module.system.service'
    'ISysConfigService' = 'com.card.learn.module.system.service'
    'ISysOperLogService' = 'com.card.learn.module.system.service'
    'ISysRequestLogService' = 'com.card.learn.module.system.service'
    'SysUserServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysRoleServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysMenuServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysConfigServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysOperLogServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysRequestLogServiceImpl' = 'com.card.learn.module.system.service.impl'
    'SysUserMapper' = 'com.card.learn.module.system.mapper'
    'SysRoleMapper' = 'com.card.learn.module.system.mapper'
    'SysMenuMapper' = 'com.card.learn.module.system.mapper'
    'SysUserRoleMapper' = 'com.card.learn.module.system.mapper'
    'SysRoleMenuMapper' = 'com.card.learn.module.system.mapper'
    'SysConfigMapper' = 'com.card.learn.module.system.mapper'
    'SysOperLogMapper' = 'com.card.learn.module.system.mapper'
    'SysRequestLogMapper' = 'com.card.learn.module.system.mapper'
    'SysUser' = 'com.card.learn.module.system.model.entity'
    'SysRole' = 'com.card.learn.module.system.model.entity'
    'SysMenu' = 'com.card.learn.module.system.model.entity'
    'SysUserRole' = 'com.card.learn.module.system.model.entity'
    'SysRoleMenu' = 'com.card.learn.module.system.model.entity'
    'SysConfig' = 'com.card.learn.module.system.model.entity'
    'SysOperLog' = 'com.card.learn.module.system.model.entity'
    'SysRequestLog' = 'com.card.learn.module.system.model.entity'
    'UserQueryDTO' = 'com.card.learn.module.system.model.dto'
    'ConfigUpdateDTO' = 'com.card.learn.module.system.model.dto'
    'SprintConfigDTO' = 'com.card.learn.module.system.model.dto'
    'SprintConfigUpdateDTO' = 'com.card.learn.module.system.model.dto'
    'OperLogQueryDTO' = 'com.card.learn.module.system.model.dto'
    'RequestLogQueryDTO' = 'com.card.learn.module.system.model.dto'
    'UserVO' = 'com.card.learn.module.system.model.vo'
    'UserDetailVO' = 'com.card.learn.module.system.model.vo'
    'RequestLogStatsVO' = 'com.card.learn.module.system.model.vo'
}

$groupMap['auth'] = @{
    'SysLoginController' = 'com.card.learn.module.auth.controller'
    'CaptchaController' = 'com.card.learn.module.auth.controller'
    'MiniAuthController' = 'com.card.learn.module.auth.controller'
    'AuthService' = 'com.card.learn.module.auth.service'
    'CaptchaService' = 'com.card.learn.module.auth.service'
    'IEmailAuthService' = 'com.card.learn.module.auth.service'
    'AuthServiceImpl' = 'com.card.learn.module.auth.service.impl'
    'CaptchaServiceImpl' = 'com.card.learn.module.auth.service.impl'
    'EmailAuthServiceImpl' = 'com.card.learn.module.auth.service.impl'
    'LoginDTO' = 'com.card.learn.module.auth.model.dto'
    'DeleteAccountDTO' = 'com.card.learn.module.auth.model.dto'
    'EmailRegisterDTO' = 'com.card.learn.module.auth.model.dto'
    'ResetPasswordDTO' = 'com.card.learn.module.auth.model.dto'
    'SendEmailCodeDTO' = 'com.card.learn.module.auth.model.dto'
    'UpdateProfileDTO' = 'com.card.learn.module.auth.model.dto'
    'LoginVO' = 'com.card.learn.module.auth.model.vo'
    'LoginUserInfoVO' = 'com.card.learn.module.auth.model.vo'
    'EmailCodeKeyVO' = 'com.card.learn.module.auth.model.vo'
    'CaptchaVO' = 'com.card.learn.module.auth.model.vo'
}

$groupMap['content'] = @{
    'BizMajorController' = 'com.card.learn.module.content.controller'
    'BizSubjectController' = 'com.card.learn.module.content.controller'
    'BizTagController' = 'com.card.learn.module.content.controller'
    'BizCardController' = 'com.card.learn.module.content.controller'
    'AdminCardController' = 'com.card.learn.module.content.controller'
    'MiniCardController' = 'com.card.learn.module.content.controller'
    'MiniCatalogController' = 'com.card.learn.module.content.controller'
    'IBizMajorService' = 'com.card.learn.module.content.service'
    'IBizSubjectService' = 'com.card.learn.module.content.service'
    'IBizTagService' = 'com.card.learn.module.content.service'
    'IBizCardService' = 'com.card.learn.module.content.service'
    'IBizCardTagService' = 'com.card.learn.module.content.service'
    'IBizCardDraftService' = 'com.card.learn.module.content.service'
    'IBizCardAuditLogService' = 'com.card.learn.module.content.service'
    'MiniCatalogService' = 'com.card.learn.module.content.service'
    'BizMajorServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizSubjectServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizTagServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizCardServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizCardTagServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizCardDraftServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizCardAuditLogServiceImpl' = 'com.card.learn.module.content.service.impl'
    'MiniCatalogServiceImpl' = 'com.card.learn.module.content.service.impl'
    'BizMajorMapper' = 'com.card.learn.module.content.mapper'
    'BizSubjectMapper' = 'com.card.learn.module.content.mapper'
    'BizTagMapper' = 'com.card.learn.module.content.mapper'
    'BizCardMapper' = 'com.card.learn.module.content.mapper'
    'BizCardTagMapper' = 'com.card.learn.module.content.mapper'
    'BizCardDraftMapper' = 'com.card.learn.module.content.mapper'
    'BizCardAuditLogMapper' = 'com.card.learn.module.content.mapper'
    'BizMajor' = 'com.card.learn.module.content.model.entity'
    'BizSubject' = 'com.card.learn.module.content.model.entity'
    'BizTag' = 'com.card.learn.module.content.model.entity'
    'BizCard' = 'com.card.learn.module.content.model.entity'
    'BizCardTag' = 'com.card.learn.module.content.model.entity'
    'BizCardDraft' = 'com.card.learn.module.content.model.entity'
    'BizCardAuditLog' = 'com.card.learn.module.content.model.entity'
    'MajorQueryDTO' = 'com.card.learn.module.content.model.dto'
    'SubjectQueryDTO' = 'com.card.learn.module.content.model.dto'
    'TagQueryDTO' = 'com.card.learn.module.content.model.dto'
    'CardQueryDTO' = 'com.card.learn.module.content.model.dto'
    'CardCreateDTO' = 'com.card.learn.module.content.model.dto'
    'CardAuditDTO' = 'com.card.learn.module.content.model.dto'
    'AuditCardQueryDTO' = 'com.card.learn.module.content.model.dto'
    'BatchAuditDTO' = 'com.card.learn.module.content.model.dto'
    'MyCardQueryDTO' = 'com.card.learn.module.content.model.dto'
    'MiniCardQueryDTO' = 'com.card.learn.module.content.model.dto'
    'MiniMajorDTO' = 'com.card.learn.module.content.model.dto'
    'MiniSubjectDTO' = 'com.card.learn.module.content.model.dto'
    'MiniCardDTO' = 'com.card.learn.module.content.model.dto'
    'SubjectVO' = 'com.card.learn.module.content.model.vo'
    'TagVO' = 'com.card.learn.module.content.model.vo'
    'CardVO' = 'com.card.learn.module.content.model.vo'
    'CardAuditVO' = 'com.card.learn.module.content.model.vo'
    'MyCardVO' = 'com.card.learn.module.content.model.vo'
    'MyCardStatsVO' = 'com.card.learn.module.content.model.vo'
    'AuditResultVO' = 'com.card.learn.module.content.model.vo'
}

$groupMap['incentive'] = @{
    'IncentiveController' = 'com.card.learn.module.incentive.controller'
    'AdminIncentiveController' = 'com.card.learn.module.incentive.controller'
    'IIncentiveService' = 'com.card.learn.module.incentive.service'
    'ExpLevelService' = 'com.card.learn.module.incentive.service'
    'AchievementService' = 'com.card.learn.module.incentive.service'
    'LearningGoalService' = 'com.card.learn.module.incentive.service'
    'RankingService' = 'com.card.learn.module.incentive.service'
    'DailyCountService' = 'com.card.learn.module.incentive.service'
    'IncentiveServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'ExpLevelServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'AchievementServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'LearningGoalServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'RankingServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'DailyCountServiceImpl' = 'com.card.learn.module.incentive.service.impl'
    'BizUserLevelMapper' = 'com.card.learn.module.incentive.mapper'
    'BizExpLogMapper' = 'com.card.learn.module.incentive.mapper'
    'BizAchievementMapper' = 'com.card.learn.module.incentive.mapper'
    'BizUserAchievementMapper' = 'com.card.learn.module.incentive.mapper'
    'BizLearningGoalMapper' = 'com.card.learn.module.incentive.mapper'
    'BizGoalRecordMapper' = 'com.card.learn.module.incentive.mapper'
    'BizUserDailyCountMapper' = 'com.card.learn.module.incentive.mapper'
    'BizLearningStreakMapper' = 'com.card.learn.module.incentive.mapper'
    'BizUserLevel' = 'com.card.learn.module.incentive.model.entity'
    'BizExpLog' = 'com.card.learn.module.incentive.model.entity'
    'BizAchievement' = 'com.card.learn.module.incentive.model.entity'
    'BizUserAchievement' = 'com.card.learn.module.incentive.model.entity'
    'BizLearningGoal' = 'com.card.learn.module.incentive.model.entity'
    'BizGoalRecord' = 'com.card.learn.module.incentive.model.entity'
    'BizUserDailyCount' = 'com.card.learn.module.incentive.model.entity'
    'BizLearningStreak' = 'com.card.learn.module.incentive.model.entity'
    'GoalSetDTO' = 'com.card.learn.module.incentive.model.dto'
    'AchievementCheckDTO' = 'com.card.learn.module.incentive.model.dto'
    'RankQueryDTO' = 'com.card.learn.module.incentive.model.dto'
    'AchievementVO' = 'com.card.learn.module.incentive.model.vo'
    'AchievementListVO' = 'com.card.learn.module.incentive.model.vo'
    'AchievementCheckVO' = 'com.card.learn.module.incentive.model.vo'
    'AchievementStatsVO' = 'com.card.learn.module.incentive.model.vo'
    'ExpLogVO' = 'com.card.learn.module.incentive.model.vo'
    'UserLevelVO' = 'com.card.learn.module.incentive.model.vo'
    'LearningGoalVO' = 'com.card.learn.module.incentive.model.vo'
    'GoalProgressVO' = 'com.card.learn.module.incentive.model.vo'
    'RankVO' = 'com.card.learn.module.incentive.model.vo'
}

$groupMap['learning'] = @{
    'LearningController' = 'com.card.learn.module.learning.controller'
    'BizUserProgressController' = 'com.card.learn.module.learning.controller'
    'MiniLearningController' = 'com.card.learn.module.learning.controller'
    'ILearningService' = 'com.card.learn.module.learning.service'
    'ReviewPlanService' = 'com.card.learn.module.learning.service'
    'DeviceService' = 'com.card.learn.module.learning.service'
    'IBizUserProgressService' = 'com.card.learn.module.learning.service'
    'IBizStudyHistoryService' = 'com.card.learn.module.learning.service'
    'IWeakPointService' = 'com.card.learn.module.learning.service'
    'MiniLearningService' = 'com.card.learn.module.learning.service'
    'LearningServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'ReviewPlanServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'DeviceServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'BizUserProgressServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'BizStudyHistoryServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'WeakPointServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'MiniLearningServiceImpl' = 'com.card.learn.module.learning.service.impl'
    'LearningIncentiveSupport' = 'com.card.learn.module.learning.service.impl'
    'BizUserProgressMapper' = 'com.card.learn.module.learning.mapper'
    'BizReviewPlanMapper' = 'com.card.learn.module.learning.mapper'
    'BizStudyHistoryMapper' = 'com.card.learn.module.learning.mapper'
    'BizWeakPointMapper' = 'com.card.learn.module.learning.mapper'
    'BizUserDeviceMapper' = 'com.card.learn.module.learning.mapper'
    'BizUserProgress' = 'com.card.learn.module.learning.model.entity'
    'BizReviewPlan' = 'com.card.learn.module.learning.model.entity'
    'BizStudyHistory' = 'com.card.learn.module.learning.model.entity'
    'BizWeakPoint' = 'com.card.learn.module.learning.model.entity'
    'BizUserDevice' = 'com.card.learn.module.learning.model.entity'
    'SimpleReviewDTO' = 'com.card.learn.module.learning.model.dto'
    'SM2ReviewDTO' = 'com.card.learn.module.learning.model.dto'
    'DeviceRegisterDTO' = 'com.card.learn.module.learning.model.dto'
    'AdminReviewPlanQueryDTO' = 'com.card.learn.module.learning.model.dto'
    'StudiedCardQueryDTO' = 'com.card.learn.module.learning.model.dto'
    'CardStudyHistoryQueryDTO' = 'com.card.learn.module.learning.model.dto'
    'MiniProgressDTO' = 'com.card.learn.module.learning.model.dto'
    'SM2ProgressVO' = 'com.card.learn.module.learning.model.vo'
    'ReviewResultVO' = 'com.card.learn.module.learning.model.vo'
    'ReviewPlanVO' = 'com.card.learn.module.learning.model.vo'
    'AdminReviewPlanVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectProgressVO' = 'com.card.learn.module.learning.model.vo'
    'UserStreakVO' = 'com.card.learn.module.learning.model.vo'
    'ProgressStatsVO' = 'com.card.learn.module.learning.model.vo'
    'WeakPointVO' = 'com.card.learn.module.learning.model.vo'
    'StudiedCardVO' = 'com.card.learn.module.learning.model.vo'
    'CardStudyHistoryVO' = 'com.card.learn.module.learning.model.vo'
    'StudyHistoryRecordVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectStatsVO' = 'com.card.learn.module.learning.model.vo'
    'UserStatsVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectMasteryVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectStatusCountVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectTotalVO' = 'com.card.learn.module.learning.model.vo'
    'LearningStatsVO' = 'com.card.learn.module.learning.model.vo'
    'DailyLearnTrendVO' = 'com.card.learn.module.learning.model.vo'
    'UserLearnRankVO' = 'com.card.learn.module.learning.model.vo'
    'SubjectLearnStatsVO' = 'com.card.learn.module.learning.model.vo'
    'SM2Algorithm' = 'com.card.learn.module.learning.algorithm'
}

$groupMap['community'] = @{
    'AdminCommentController' = 'com.card.learn.module.community.controller'
    'AdminFeedbackController' = 'com.card.learn.module.community.controller'
    'MiniCommentController' = 'com.card.learn.module.community.controller'
    'MiniReplyController' = 'com.card.learn.module.community.controller'
    'MiniLikeController' = 'com.card.learn.module.community.controller'
    'MiniFeedbackController' = 'com.card.learn.module.community.controller'
    'IBizCardCommentService' = 'com.card.learn.module.community.service'
    'IBizCardReplyService' = 'com.card.learn.module.community.service'
    'IBizCommentLikeService' = 'com.card.learn.module.community.service'
    'IBizFeedbackService' = 'com.card.learn.module.community.service'
    'BizCardCommentServiceImpl' = 'com.card.learn.module.community.service.impl'
    'BizCardReplyServiceImpl' = 'com.card.learn.module.community.service.impl'
    'BizCommentLikeServiceImpl' = 'com.card.learn.module.community.service.impl'
    'BizFeedbackServiceImpl' = 'com.card.learn.module.community.service.impl'
    'BizCardCommentMapper' = 'com.card.learn.module.community.mapper'
    'BizCardReplyMapper' = 'com.card.learn.module.community.mapper'
    'BizCommentLikeMapper' = 'com.card.learn.module.community.mapper'
    'BizFeedbackMapper' = 'com.card.learn.module.community.mapper'
    'BizCardComment' = 'com.card.learn.module.community.model.entity'
    'BizCardReply' = 'com.card.learn.module.community.model.entity'
    'BizCommentLike' = 'com.card.learn.module.community.model.entity'
    'BizFeedback' = 'com.card.learn.module.community.model.entity'
    'CommentQueryDTO' = 'com.card.learn.module.community.model.dto'
    'CommentSubmitDTO' = 'com.card.learn.module.community.model.dto'
    'FeedbackQueryDTO' = 'com.card.learn.module.community.model.dto'
    'NoteQueryDTO' = 'com.card.learn.module.community.model.dto'
    'UserFeedbackQueryDTO' = 'com.card.learn.module.community.model.dto'
    'CommentVO' = 'com.card.learn.module.community.model.vo'
    'CommentStats' = 'com.card.learn.module.community.model.vo'
    'ReplyVO' = 'com.card.learn.module.community.model.vo'
    'FeedbackVO' = 'com.card.learn.module.community.model.vo'
    'NoteVO' = 'com.card.learn.module.community.model.vo'
}

$groupMap['report'] = @{
    'LearningReportController' = 'com.card.learn.module.report.controller'
    'DashboardController' = 'com.card.learn.module.report.controller'
    'IReportService' = 'com.card.learn.module.report.service'
    'ILearningStatsService' = 'com.card.learn.module.report.service'
    'ReportServiceImpl' = 'com.card.learn.module.report.service.impl'
    'ReportMetricsCalculator' = 'com.card.learn.module.report.service.impl'
    'LearningStatsServiceImpl' = 'com.card.learn.module.report.service.impl'
    'BizLearningReportMapper' = 'com.card.learn.module.report.mapper'
    'BizDailyStatsSnapshotMapper' = 'com.card.learn.module.report.mapper'
    'BizLearningReport' = 'com.card.learn.module.report.model.entity'
    'BizDailyStatsSnapshot' = 'com.card.learn.module.report.model.entity'
    'ReportQueryDTO' = 'com.card.learn.module.report.model.dto'
    'ReportDetailVO' = 'com.card.learn.module.report.model.vo'
    'ReportListVO' = 'com.card.learn.module.report.model.vo'
    'ReportOverviewVO' = 'com.card.learn.module.report.model.vo'
    'MasteryTrendVO' = 'com.card.learn.module.report.model.vo'
    'TrendPointVO' = 'com.card.learn.module.report.model.vo'
    'LearningHabitsVO' = 'com.card.learn.module.report.model.vo'
    'SubjectAnalysisVO' = 'com.card.learn.module.report.model.vo'
    'ComparisonVO' = 'com.card.learn.module.report.model.vo'
    'SuggestionVO' = 'com.card.learn.module.report.model.vo'
    'DashboardStatsVO' = 'com.card.learn.module.report.model.vo'
    'DayLearnDetailVO' = 'com.card.learn.module.report.model.vo'
}

$groupMap['ai'] = @{
    'AiController' = 'com.card.learn.module.ai.controller'
    'AiCardService' = 'com.card.learn.module.ai.service'
    'AiCardServiceImpl' = 'com.card.learn.module.ai.service.impl'
    'AiCardDTO' = 'com.card.learn.module.ai.model.dto'
    'AiConvertDTO' = 'com.card.learn.module.ai.model.dto'
}

$map = @{}
foreach ($g in $Groups) {
    if (-not $groupMap.Contains($g)) { throw "未知组: $g" }
    foreach ($k in $groupMap[$g].Keys) { $map[$k] = $groupMap[$g][$k] }
}

$fullMap = @{}
foreach ($g in $groupMap.Keys) {
    foreach ($k in $groupMap[$g].Keys) { $fullMap[$k] = $groupMap[$g][$k] }
}

# ---------------------------------------------------------------------------
# 1. 移动 java 文件
# ---------------------------------------------------------------------------
$moved = 0
foreach ($cls in $map.Keys) {
    $targetPkg = $map[$cls]
    $targetRel = $targetPkg.Replace('com.card.learn.', '').Replace('.', '\')
    $targetDir = Join-Path $javaBase $targetRel
    $targetFile = Join-Path $targetDir ($cls + '.java')
    if (Test-Path $targetFile) { continue }

    $found = Get-ChildItem -Path $javaBase -Recurse -Filter ($cls + '.java') | Where-Object { $_.FullName -ne $targetFile } | Select-Object -First 1
    if (-not $found) { Write-Warning "找不到源文件: $cls.java"; continue }
    if (-not (Test-Path $targetDir)) { New-Item -ItemType Directory -Path $targetDir -Force | Out-Null }
    Move-Item -LiteralPath $found.FullName -Destination $targetFile -Force
    $moved++
}

# ---------------------------------------------------------------------------
# 2. 建立“已迁移类 -> 全限定名”索引
# ---------------------------------------------------------------------------
$migratedFqcn = @{}
foreach ($cls in $fullMap.Keys) {
    $pkg = $fullMap[$cls]
    $rel = $pkg.Replace('com.card.learn.', '').Replace('.', '\')
    $f = Join-Path (Join-Path $javaBase $rel) ($cls + '.java')
    if (Test-Path $f) { $migratedFqcn[$cls] = $pkg + '.' + $cls }
}

# ---------------------------------------------------------------------------
# 3. 重写 package + 既有 import
# ---------------------------------------------------------------------------
$javaFiles = @(Get-ChildItem -Path $javaBase -Recurse -Filter *.java)
foreach ($f in $javaFiles) {
    $text = [System.IO.File]::ReadAllText($f.FullName, [System.Text.Encoding]::UTF8)
    $orig = $text
    $cls = $f.BaseName

    if ($migratedFqcn.ContainsKey($cls)) {
        $newPkg = $fullMap[$cls]
        $text = [regex]::Replace($text, '(?m)^package\s+[\w.]+;', 'package ' + $newPkg + ';')
    }

    # 移除"已被清空"的通配符 import（后续步骤会按引用补精确 import）
    # 只有当该包目录下已无直接 java 文件时才移除，避免部分迁移时丢失引用
    $wm = [regex]::Matches($text, '(?m)^import\s+com\.card\.learn\.([\w.]+)\.\*;\s*\r?\n')
    for ($wi = $wm.Count - 1; $wi -ge 0; $wi--) {
        $w = $wm[$wi]
        $subPkg = $w.Groups[1].Value
        $subDir = Join-Path $javaBase ($subPkg.Replace('.', '\'))
        $remain = 0
        if (Test-Path $subDir) {
            $remain = @(Get-ChildItem -Path $subDir -Filter *.java -File).Count
        }
        if ($remain -eq 0) {
            $text = $text.Substring(0, $w.Index) + $text.Substring($w.Index + $w.Length)
        }
    }

    # 精确 import 改写：com.card.learn.<anything>.<Cls>; -> 新全限定名
    $matches2 = [regex]::Matches($text, '(?m)^(import\s+(?:static\s+)?)com\.card\.learn\.[\w.]+\.(\w+);')
    for ($mi = $matches2.Count - 1; $mi -ge 0; $mi--) {
        $m2 = $matches2[$mi]
        $c2 = $m2.Groups[2].Value
        if ($migratedFqcn.ContainsKey($c2)) {
            $repl = $m2.Groups[1].Value + $migratedFqcn[$c2] + ';'
            $text = $text.Substring(0, $m2.Index) + $repl + $text.Substring($m2.Index + $m2.Length)
        }
    }

    if ($text -ne $orig) { [System.IO.File]::WriteAllText($f.FullName, $text, $utf8NoBom) }
}

# ---------------------------------------------------------------------------
# 4. 按引用补全缺失 import
# ---------------------------------------------------------------------------
foreach ($f in (Get-ChildItem -Path $javaBase -Recurse -Filter *.java)) {
    $text = [System.IO.File]::ReadAllText($f.FullName, [System.Text.Encoding]::UTF8)
    $cls = $f.BaseName

    $nl = "`n"
    if ($text.Contains("`r`n")) { $nl = "`r`n" }

    $pm = [regex]::Match($text, '(?m)^package\s+([\w.]+);')
    $ownPkg = ''
    if ($pm.Success) { $ownPkg = $pm.Groups[1].Value }

    $body = [regex]::Replace($text, '(?m)^(package|import)\s+.*$', '')

    $need = New-Object System.Collections.Generic.List[string]
    foreach ($c in $migratedFqcn.Keys) {
        if ($c -eq $cls) { continue }
        $fq = $migratedFqcn[$c]
        $idx = $fq.LastIndexOf('.')
        $pkgOf = $fq.Substring(0, $idx)
        if ($pkgOf -eq $ownPkg) { continue }
        if ($text.Contains('import ' + $fq + ';')) { continue }
        if ([regex]::IsMatch($body, '\b' + [regex]::Escape($c) + '\b')) { $need.Add($fq) }
    }
    if ($need.Count -eq 0) { continue }

    $lines = New-Object System.Collections.Generic.List[string]
    $lines.AddRange([string[]]([regex]::Split($text, '\r?\n')))

    $lastImport = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i].StartsWith('import ')) { $lastImport = $i }
    }
    $newImports = @($need | Sort-Object -Unique | ForEach-Object { 'import ' + $_ + ';' })
    if ($lastImport -ge 0) {
        $lines.InsertRange($lastImport + 1, [string[]]$newImports)
    } else {
        $pkgLine = -1
        for ($i = 0; $i -lt $lines.Count; $i++) {
            if ($lines[$i].StartsWith('package ')) { $pkgLine = $i; break }
        }
        if ($pkgLine -ge 0) {
            $insert = @('') + $newImports
            $lines.InsertRange($pkgLine + 1, [string[]]$insert)
        }
    }
    [System.IO.File]::WriteAllText($f.FullName, ($lines -join $nl), $utf8NoBom)
}

# ---------------------------------------------------------------------------
# 5. XML：按域移动
# ---------------------------------------------------------------------------
$xmlDomain = @{
    'SysConfigMapper' = 'system'; 'SysMenuMapper' = 'system'; 'SysOperLogMapper' = 'system'
    'SysRequestLogMapper' = 'system'; 'SysRoleMapper' = 'system'; 'SysRoleMenuMapper' = 'system'
    'SysUserMapper' = 'system'; 'SysUserRoleMapper' = 'system'
    'BizMajorMapper' = 'content'; 'BizSubjectMapper' = 'content'; 'BizTagMapper' = 'content'
    'BizCardMapper' = 'content'; 'BizCardTagMapper' = 'content'; 'BizCardDraftMapper' = 'content'
    'BizCardAuditLogMapper' = 'content'
    'BizUserProgressMapper' = 'learning'; 'BizReviewPlanMapper' = 'learning'
    'BizStudyHistoryMapper' = 'learning'; 'BizWeakPointMapper' = 'learning'
    'BizUserDeviceMapper' = 'learning'
    'BizCardCommentMapper' = 'community'; 'BizCardReplyMapper' = 'community'
    'BizCommentLikeMapper' = 'community'; 'BizFeedbackMapper' = 'community'
    'BizUserLevelMapper' = 'incentive'; 'BizExpLogMapper' = 'incentive'
    'BizAchievementMapper' = 'incentive'; 'BizUserAchievementMapper' = 'incentive'
    'BizLearningGoalMapper' = 'incentive'; 'BizGoalRecordMapper' = 'incentive'
    'BizUserDailyCountMapper' = 'incentive'; 'BizLearningStreakMapper' = 'incentive'
    'BizLearningReportMapper' = 'report'; 'BizDailyStatsSnapshotMapper' = 'report'
}

$xmlMoved = 0
if (-not $SkipXml) {
    if (Test-Path $xmlBase) {
        foreach ($xf in (Get-ChildItem -Path $xmlBase -Filter *.xml -File)) {
            $cls = $xf.BaseName
            $domain = $xmlDomain[$cls]
            if (-not $domain) { Write-Warning "XML 未定义域归属: $($xf.Name)"; continue }
            $targetDir = Join-Path $xmlBase $domain
            $targetFile = Join-Path $targetDir $xf.Name
            if (-not (Test-Path $targetDir)) { New-Item -ItemType Directory -Path $targetDir -Force | Out-Null }
            Move-Item -LiteralPath $xf.FullName -Destination $targetFile -Force
            $xmlMoved++
        }
    }
}

# ---------------------------------------------------------------------------
# 6. XML：改写全限定类名
# ---------------------------------------------------------------------------
if (-not $SkipXml) {
    foreach ($xf in (Get-ChildItem -Path $xmlBase -Recurse -Filter *.xml -File)) {
        $text = [System.IO.File]::ReadAllText($xf.FullName, [System.Text.Encoding]::UTF8)
        $orig = $text
        foreach ($cls in $fullMap.Keys) {
            $newFq = $fullMap[$cls] + '.' + $cls
            $text = [regex]::Replace($text, 'com\.card\.learn\.[\w.]*\.' + [regex]::Escape($cls) + '\b', $newFq)
        }
        if ($text -ne $orig) { [System.IO.File]::WriteAllText($xf.FullName, $text, $utf8NoBom) }
    }
}

Write-Output ("groups      : " + ($Groups -join ','))
Write-Output ("java moved  : " + $moved)
Write-Output ("xml moved   : " + $xmlMoved)
Write-Output ("mapped      : " + $map.Count)
Write-Output ("indexed     : " + $migratedFqcn.Count)
