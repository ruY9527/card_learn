/**
 * 刷卡学习页通用格式化与状态映射 composable（v2.4 模块化拆分起点）
 */
export function useStudyFormatters() {
  const formatIntervalDays = (days?: number): string => {
    if (!days || days <= 0) return '今天'
    if (days === 1) return '1天后'
    if (days < 30) return `${days}天后`
    const months = Math.round((days / 30) * 10) / 10
    return `${months}个月后`
  }

  const getMasteryLabel = (status?: number): string => {
    if (status === 2) return '已掌握'
    if (status === 1) return '模糊'
    if (status === 0) return '不熟'
    return '未学'
  }

  const getMasteryTagType = (status?: number): 'success' | 'warning' | 'danger' | 'info' => {
    if (status === 2) return 'success'
    if (status === 1) return 'warning'
    if (status === 0) return 'danger'
    return 'info'
  }

  return { formatIntervalDays, getMasteryLabel, getMasteryTagType }
}
