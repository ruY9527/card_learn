<template>
  <el-dialog v-model="visible" title="跨学段示范卡包导入引导（v6.3）" width="680px">
    <p class="guide-tip">
      仓库 <code>sql/json/stages/</code> 已内置 6 大学段共 <strong>90 张</strong>零错配示范卡包，可通过 CLI 幂等预演或生成导入 SQL：
    </p>

    <el-table :data="packs" border size="small" style="margin: 12px 0">
      <el-table-column prop="stage" label="学段" width="100" />
      <el-table-column prop="name" label="示范卡包" min-width="170" />
      <el-table-column prop="count" label="卡片数" width="80" />
      <el-table-column label="CLI 预演命令" min-width="240">
        <template #default="{ row }">
          <el-button size="small" link type="primary" @click="copyCmd(row.cmd)">
            复制：{{ row.cmd }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="guide-all">
      <code>python scripts/import_json_cli.py --subject stages --dry-run</code>
      <el-button size="small" type="primary" plain @click="copyCmd('python scripts/import_json_cli.py --subject stages --dry-run')">
        复制全量预演命令
      </el-button>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v)
})

const packs = [
  { stage: '初中', name: 'middle_core.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject middle --dry-run' },
  { stage: '高中', name: 'high_stem.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject high --dry-run' },
  { stage: '大学', name: 'college_cet.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject cet --dry-run' },
  { stage: '大学', name: 'college_math.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject math --dry-run' },
  { stage: '考证', name: 'cert_general.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject cert --dry-run' },
  { stage: '通用', name: 'general_skills.json', count: 15, cmd: 'python scripts/import_json_cli.py --subject general --dry-run' }
]

const copyCmd = async (cmd: string) => {
  try {
    await navigator.clipboard.writeText(cmd)
    ElMessage.success('命令已复制')
  } catch {
    ElMessage.warning('请手动复制命令')
  }
}
</script>

<style scoped lang="scss">
.guide-tip {
  font-size: 13.5px;
  color: var(--el-text-color-regular);
  margin: 0;
}
.guide-all {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--el-fill-color-light);
  font-size: 12.5px;
}
</style>
