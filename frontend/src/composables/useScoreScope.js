import { computed, ref } from 'vue'
import { scoreApi, commonApi } from '@/api'
import { useUserStore } from '@/stores/user'

/**
 * 成绩相关页面通用的“考试 / 班级 / 科目”联动选择
 * - 班级随考试的年级过滤
 * - 教师的科目限定为在该班任教的科目；管理员不限
 */
export function useScoreScope() {
  const store = useUserStore()
  const exams = ref([])
  const classes = ref([])
  const subjects = ref([])
  const myTeachings = ref([])
  const examId = ref(null)
  const classId = ref(null)
  const subjectId = ref(null)

  async function init() {
    const [e, c, s] = await Promise.all([scoreApi.exams(), commonApi.classes(), commonApi.subjects()])
    exams.value = e || []
    classes.value = c || []
    subjects.value = s || []
    if (store.isTeacher) {
      myTeachings.value = (await commonApi.myTeachings()) || []
    }
  }

  const currentExam = computed(() => exams.value.find((e) => e.id === examId.value) || null)

  const availableClasses = computed(() =>
    classes.value.filter((c) => !currentExam.value || c.gradeName === currentExam.value.gradeName)
  )

  const availableSubjects = computed(() => {
    if (store.isAdmin || !classId.value) return subjects.value
    const ids = myTeachings.value.filter((t) => t.classId === classId.value).map((t) => t.subjectId)
    return subjects.value.filter((s) => ids.includes(s.id))
  })

  return { exams, classes, subjects, examId, classId, subjectId, init, currentExam, availableClasses, availableSubjects }
}
