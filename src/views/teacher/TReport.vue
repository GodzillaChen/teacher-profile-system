<script setup>
// @author skye17
// 教师端 - 详细评价报告
// 本人最新一期五维评分 + 全校排名 + AI 规则点评，按纸质报告的版式分四节呈现
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import AppTag from '@/components/ui/AppTag.vue'
import LoadingBlock from '@/components/ui/LoadingBlock.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { listScores } from '@/api/score'
import { getTeacherByEmpNo } from '@/api/teacher'
import { getTeacherRank } from '@/api/dept'
import { summarizeTeacher } from '@/api/ai'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'
import { levelType } from '@/utils/format'

defineOptions({ name: 'TeacherReport' })

const auth = useAuthStore()
const ui = useUiStore()

const dims = ref([])          // [{ name, score, level, desc }]
const period = ref('')        // 当前评价周期，如 2025-2026-2
const total = ref(0)          // 五维平均分
const level = ref('')         // 综合等级
const rank = ref(null)        // 全校排名
const schoolCount = ref(0)    // 全校教师数
const overview = ref('')      // AI 总评
const strengths = ref([])
const weaknesses = ref([])
const suggestions = ref([])
const loading = ref(true)
const error = ref('')

const ownEmpNo = computed(() => auth.empNo || '')

function dimLevel(score) {
    if (score >= 85) return '优秀'
    if (score >= 70) return '良好'
    if (score >= 60) return '中度预警'
    return '重度预警'
}

function totalLevel(score) {
    if (score >= 85) return '优秀'
    if (score >= 70) return '良好'
    if (score >= 60) return '合格'
    return '待提升'
}

function dimDesc(name, score) {
    if (score >= 85) return `${name}表现突出，处于全校前列，建议继续保持并发挥示范作用。`
    if (score >= 70) return `${name}达到良好水平，仍有提升空间，可结合年度目标持续加强。`
    if (score >= 60) return `${name}处于预警边缘，建议制定专项提升计划，避免继续下滑。`
    return `${name}明显低于预警线，需重点关注并尽快补齐短板。`
}

// 等级标签：预警档单独用 warn/danger，其余沿用全局 levelType 口径
function dimTagType(value) {
    if (value === '重度预警') return 'danger'
    if (value === '中度预警') return 'warn'
    return levelType(value)
}

onMounted(async () => {
    if (!ownEmpNo.value) {
        error.value = '当前账号未关联教师档案，无法生成评价报告'
        loading.value = false
        return
    }
    try {
        const [scoreRows, teacher, rankData] = await Promise.all([
            listScores(ownEmpNo.value),
            getTeacherByEmpNo(ownEmpNo.value),
            getTeacherRank(ownEmpNo.value)
        ])
        period.value = scoreRows[0]?.period || ''
        const list = scoreRows.map(s => ({ name: s.dimName, score: Number(s.score) }))
        dims.value = list.map(d => ({
            ...d,
            level: dimLevel(d.score),
            desc: dimDesc(d.name, d.score)
        }))
        total.value = list.length
            ? Number((list.reduce((sum, d) => sum + d.score, 0) / list.length).toFixed(1))
            : 0
        level.value = totalLevel(total.value)

        // 全校排名：后端只返回本人名次与总人数
        rank.value = rankData?.school?.rank ?? null
        schoolCount.value = rankData?.school?.total ?? 0

        // AI 点评：失败时只展示分数，不影响报告主体
        try {
            const ai = await summarizeTeacher({
                empNo: ownEmpNo.value,
                name: teacher?.name,
                dept: teacher?.dept,
                title: teacher?.title,
                teachYears: teacher?.teachYears,
                dimensions: list
            })
            overview.value = ai?.overview || ''
            strengths.value = ai?.strengths || []
            weaknesses.value = ai?.weaknesses || []
            suggestions.value = ai?.suggestions || []
        } catch (e) {
            // 规则引擎不可用时忽略，报告仍可按分数阅读
        }
    } catch (e) {
        error.value = e.message
        ui.error(e.message)
    } finally {
        loading.value = false
    }
})
</script>

<template>
  <div class="page-root">
    <PageHeader
      title="详细评价报告"
      :sub="period ? `${period} 评价周期` : '最新评价周期'"
    />

    <div
      v-if="loading"
      class="card"
    >
      <LoadingBlock :rows="8" />
    </div>

    <div
      v-else-if="error"
      class="card"
    >
      <EmptyState
        title="暂无法生成评价报告"
        :hint="error"
      />
    </div>

    <div
      v-else
      class="card"
    >
      <div class="card__body">
        <article class="report">
          <!-- 01 综合评价结论 -->
          <div class="sec-head">
            <span class="sec-no">01</span><span class="sec-head__text">综合评价结论</span>
          </div>
          <p class="report__lead">
            本评价周期内，您的综合得分为<strong>{{ total }}</strong>分，能力等级为
            <strong>{{ level }}</strong><template v-if="rank">
              ，在全校 {{ schoolCount }} 位教师中排名第
              <strong>{{ rank }}</strong> 位
            </template>。
          </p>
          <p
            v-if="overview"
            class="report__lead mt-3"
          >
            {{ overview }}
          </p>

          <!-- 02 分维度详细评价 -->
          <div class="sec-head mt-7">
            <span class="sec-no">02</span><span class="sec-head__text">分维度详细评价</span>
          </div>
          <div
            v-for="(dim, i) in dims"
            :key="dim.name"
            class="py-4"
            :style="{ borderBottom: i < dims.length - 1 ? '1px solid var(--rule-soft)' : 'none' }"
          >
            <div class="flex items-center justify-between gap-3">
              <div style="font-weight: 600">
                {{ dim.name }}
              </div>
              <div class="flex items-center gap-3">
                <span
                  class="mono"
                  style="font-size: 18px; font-weight: 600; color: var(--navy)"
                >{{ dim.score }}</span>
                <AppTag
                  :type="dimTagType(dim.level)"
                  :text="dim.level"
                />
              </div>
            </div>
            <p class="muted mt-1.5">
              {{ dim.desc }}
            </p>
          </div>

          <!-- 03 优势与短板 -->
          <template v-if="strengths.length || weaknesses.length">
            <div class="sec-head mt-7">
              <span class="sec-no">03</span><span class="sec-head__text">优势与短板</span>
            </div>
            <div class="report__lead">
              <p
                v-for="(item, i) in strengths"
                :key="'s' + i"
                class="mb-1"
              >
                <span
                  class="mono"
                  style="color: var(--brass)"
                >优势 {{ i + 1 }}</span>：{{ item }}
              </p>
              <p
                v-for="(item, i) in weaknesses"
                :key="'w' + i"
                class="mb-1"
              >
                <span
                  class="mono"
                  style="color: var(--danger)"
                >短板 {{ i + 1 }}</span>：{{ item }}
              </p>
            </div>
          </template>

          <!-- 04 改进建议 -->
          <template v-if="suggestions.length">
            <div class="sec-head mt-7">
              <span class="sec-no">04</span><span class="sec-head__text">改进建议</span>
            </div>
            <div class="report__lead">
              <p
                v-for="(item, i) in suggestions"
                :key="'g' + i"
                class="mb-1"
              >
                <span
                  class="mono"
                  style="color: var(--brass)"
                >{{ String(i + 1).padStart(2, '0') }}</span>
                {{ item }}
              </p>
            </div>
          </template>
        </article>
      </div>
    </div>
  </div>
</template>
