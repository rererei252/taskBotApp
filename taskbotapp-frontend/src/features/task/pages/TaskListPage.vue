<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'

type Priority = 'low' | 'medium' | 'high'
type TaskStatus = 'todo' | 'doing' | 'done'
type TaskFilter = 'all' | 'open' | 'done'
type SortKey = 'dueAsc' | 'startAsc' | 'updatedDesc' | 'priorityDesc'

type TaskForm = {
  title: string
  startDate: string
  startTime: string
  dueDate: string
  dueTime: string
  allDay: boolean
  priority: Priority
  status: TaskStatus
  detail: string
  locationUrl: string
}

type TaskItem = {
  id: number
  userId: number
  title: string
  startAt: string
  dueAt: string
  priority: Priority
  status: TaskStatus
  allDay: boolean
  detail: string | null
  locationUrl: string | null
  createdAt: string
  updatedAt: string
}

const labels = {
  pageTitle: 'タスク一覧',
  pageDescription: '月単位でタスクを確認し、検索・絞り込み・編集ができます。',
  addTask: 'タスク追加',
  loading: '読み込み中です...',
  loadError: 'タスクの取得に失敗しました',
  empty: '条件に一致するタスクがありません',
  year: '年',
  month: '月',
  keyword: 'キーワード',
  keywordPlaceholder: 'タスク名・詳細で検索',
  status: 'ステータス',
  priority: '優先度',
  sort: '並び替え',
  all: 'すべて',
  open: '未完了',
  done: '完了',
  priorityAll: 'すべて',
  priorityLow: '低',
  priorityMedium: '中',
  priorityHigh: '高',
  sortDueAsc: '締切が近い順',
  sortStartAsc: '開始が早い順',
  sortUpdatedDesc: '更新が新しい順',
  sortPriorityDesc: '優先度が高い順',
  total: '総件数',
  rowTitle: 'タスク名',
  rowStartAt: '開始日時',
  rowDueAt: '締切日時',
  rowPriority: '優先度',
  rowStatus: '状態',
  rowMeeting: '会議',
  joinMeeting: '会議へ参加',
  no: 'なし',
  taskModalTitle: 'タスクを追加',
  editTaskModalTitle: 'タスクを編集',
  title: 'タスク名',
  startAt: 'タスク開始日時',
  dueAt: 'タスク締切日時',
  allDay: '終日タスク',
  detail: 'タスク詳細',
  locationUrl: '開催場所URL',
  close: '閉じる',
  cancel: 'キャンセル',
  save: '保存',
  update: '更新',
  delete: '削除',
  saving: '保存中...',
  updating: '更新中...',
  deleting: '削除中...',
  saveSuccess: '保存できました',
  deleteSuccess: '削除できました',
  statusTodo: '未着手',
  statusDoing: '進行中',
  statusDone: '完了',
  allDayTime: '終日',
  locationPlaceholder: 'https://teams.microsoft.com/...',
  invalidUrl: 'URLは https:// または http:// 形式で入力してください',
  requiredTitle: 'タスク名は必須です',
  requiredStart: '開始日時は必須です',
  requiredDue: '締切日時は必須です',
  invalidRange: '締切日時は開始日時以降にしてください',
  deleteConfirm: 'このタスクを削除しますか？',
}

const now = new Date()
const selectedYear = ref(String(now.getFullYear()))
const selectedMonth = ref(String(now.getMonth() + 1))
const keyword = ref('')
const statusFilter = ref<TaskFilter>('all')
const priorityFilter = ref<'all' | Priority>('all')
const sortKey = ref<SortKey>('dueAsc')
const tasks = ref<TaskItem[]>([])
const isLoadingTasks = ref(false)
const taskLoadError = ref('')
const isTaskModalOpen = ref(false)
const editingTaskId = ref<number | null>(null)
const isSavingTask = ref(false)
const isDeletingTask = ref(false)
const taskFormError = ref('')
const successNotice = ref('')

const taskForm = ref<TaskForm>({
  title: '',
  startDate: '',
  startTime: '',
  dueDate: '',
  dueTime: '',
  allDay: false,
  priority: 'medium',
  status: 'todo',
  detail: '',
  locationUrl: '',
})

let successNoticeTimer: ReturnType<typeof setTimeout> | null = null

const yearOptions = computed(() => {
  const currentYear = new Date().getFullYear()
  return Array.from({ length: 7 }, (_, index) => currentYear - 3 + index)
})

const isEditingTask = computed(() => editingTaskId.value !== null)
const modalTitle = computed(() => (isEditingTask.value ? labels.editTaskModalTitle : labels.taskModalTitle))
const submitLabel = computed(() => {
  if (isSavingTask.value) return isEditingTask.value ? labels.updating : labels.saving
  return isEditingTask.value ? labels.update : labels.save
})
const deleteLabel = computed(() => (isDeletingTask.value ? labels.deleting : labels.delete))

const priorityRank: Record<Priority, number> = {
  high: 3,
  medium: 2,
  low: 1,
}

const filteredTasks = computed(() => {
  const normalizedKeyword = keyword.value.trim().toLowerCase()

  return [...tasks.value]
    .filter((task) => {
      if (statusFilter.value === 'open' && task.status === 'done') return false
      if (statusFilter.value === 'done' && task.status !== 'done') return false
      if (priorityFilter.value !== 'all' && task.priority !== priorityFilter.value) return false

      if (!normalizedKeyword) return true
      const haystack = `${task.title} ${task.detail ?? ''}`.toLowerCase()
      return haystack.includes(normalizedKeyword)
    })
    .sort((a, b) => {
      switch (sortKey.value) {
        case 'startAsc':
          return new Date(a.startAt).getTime() - new Date(b.startAt).getTime()
        case 'updatedDesc':
          return new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
        case 'priorityDesc':
          return priorityRank[b.priority] - priorityRank[a.priority] || new Date(a.dueAt).getTime() - new Date(b.dueAt).getTime()
        case 'dueAsc':
        default:
          return new Date(a.dueAt).getTime() - new Date(b.dueAt).getTime()
      }
    })
})

const openCount = computed(() => tasks.value.filter((task) => task.status !== 'done').length)
const doneCount = computed(() => tasks.value.filter((task) => task.status === 'done').length)

const formatDateTime = (iso: string, allDay: boolean): string => {
  const date = new Date(iso)
  const datePart = new Intl.DateTimeFormat('ja-JP', {
    month: 'numeric',
    day: 'numeric',
  }).format(date)

  if (allDay) return `${datePart} ${labels.allDayTime}`

  const timePart = new Intl.DateTimeFormat('ja-JP', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(date)

  return `${datePart} ${timePart}`
}

const formatPriority = (priority: Priority): string => {
  if (priority === 'high') return labels.priorityHigh
  if (priority === 'medium') return labels.priorityMedium
  return labels.priorityLow
}

const formatStatus = (status: TaskStatus): string => {
  if (status === 'doing') return labels.statusDoing
  if (status === 'done') return labels.statusDone
  return labels.statusTodo
}

const toDateInputValue = (date: Date): string => {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

const toTimeInputValue = (date: Date): string => {
  const hh = String(date.getHours()).padStart(2, '0')
  const mm = String(date.getMinutes()).padStart(2, '0')
  return `${hh}:${mm}`
}

const openMeetingLink = (url: string | null): void => {
  if (!url) return
  window.open(url, '_blank', 'noopener,noreferrer')
}

const showSuccessNotice = (message: string): void => {
  successNotice.value = message
  if (successNoticeTimer) clearTimeout(successNoticeTimer)
  successNoticeTimer = setTimeout(() => {
    successNotice.value = ''
    successNoticeTimer = null
  }, 2200)
}

const resetTaskForm = (): void => {
  const baseDate = new Date(Number(selectedYear.value), Number(selectedMonth.value) - 1, 1)
  taskForm.value = {
    title: '',
    startDate: toDateInputValue(baseDate),
    startTime: '',
    dueDate: toDateInputValue(baseDate),
    dueTime: '',
    allDay: false,
    priority: 'medium',
    status: 'todo',
    detail: '',
    locationUrl: '',
  }
  taskFormError.value = ''
}

const forceCloseTaskModal = (): void => {
  isTaskModalOpen.value = false
  editingTaskId.value = null
  resetTaskForm()
}

const openCreateModal = (): void => {
  editingTaskId.value = null
  resetTaskForm()
  isTaskModalOpen.value = true
}

const openEditModal = (task: TaskItem): void => {
  editingTaskId.value = task.id
  taskForm.value = {
    title: task.title,
    startDate: toDateInputValue(new Date(task.startAt)),
    startTime: task.allDay ? '' : toTimeInputValue(new Date(task.startAt)),
    dueDate: toDateInputValue(new Date(task.dueAt)),
    dueTime: task.allDay ? '' : toTimeInputValue(new Date(task.dueAt)),
    allDay: task.allDay,
    priority: task.priority,
    status: task.status,
    detail: task.detail ?? '',
    locationUrl: task.locationUrl ?? '',
  }
  taskFormError.value = ''
  isTaskModalOpen.value = true
}

watch(
  () => taskForm.value.allDay,
  (allDay) => {
    if (!allDay) return
    taskForm.value.startTime = ''
    taskForm.value.dueTime = ''
  }
)

const composeTaskStartIso = (): string =>
  taskForm.value.allDay
    ? `${taskForm.value.startDate}T00:00:00+09:00`
    : `${taskForm.value.startDate}T${taskForm.value.startTime}:00+09:00`

const composeTaskDueIso = (): string =>
  taskForm.value.allDay
    ? `${taskForm.value.dueDate}T23:59:00+09:00`
    : `${taskForm.value.dueDate}T${taskForm.value.dueTime}:00+09:00`

const validateTaskForm = (): string => {
  if (!taskForm.value.title.trim()) return labels.requiredTitle
  if (!taskForm.value.startDate || (!taskForm.value.allDay && !taskForm.value.startTime)) return labels.requiredStart
  if (!taskForm.value.dueDate || (!taskForm.value.allDay && !taskForm.value.dueTime)) return labels.requiredDue

  const startAt = new Date(composeTaskStartIso())
  const dueAt = new Date(composeTaskDueIso())
  if (Number.isNaN(startAt.getTime()) || Number.isNaN(dueAt.getTime())) return labels.invalidRange
  if (dueAt.getTime() < startAt.getTime()) return labels.invalidRange

  const url = taskForm.value.locationUrl.trim()
  if (url && !/^https?:\/\//.test(url)) return labels.invalidUrl

  return ''
}

const loadTasks = async (): Promise<void> => {
  isLoadingTasks.value = true
  taskLoadError.value = ''

  try {
    const response = await fetch(
      `http://localhost:8080/api/tasks?year=${selectedYear.value}&month=${selectedMonth.value}`,
      { method: 'GET', credentials: 'include' }
    )

    if (!response.ok) throw new Error(labels.loadError)

    tasks.value = (await response.json()) as TaskItem[]
  } catch {
    tasks.value = []
    taskLoadError.value = labels.loadError
  } finally {
    isLoadingTasks.value = false
  }
}

const saveTask = async (): Promise<void> => {
  const validationMessage = validateTaskForm()
  taskFormError.value = validationMessage
  if (validationMessage) return

  isSavingTask.value = true

  try {
    const response = await fetch(
      isEditingTask.value
        ? `http://localhost:8080/api/tasks/${editingTaskId.value}`
        : 'http://localhost:8080/api/tasks',
      {
        method: isEditingTask.value ? 'PUT' : 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          title: taskForm.value.title.trim(),
          startAt: composeTaskStartIso(),
          dueAt: composeTaskDueIso(),
          priority: taskForm.value.priority,
          status: taskForm.value.status,
          allDay: taskForm.value.allDay,
          detail: taskForm.value.detail.trim() || null,
          locationUrl: taskForm.value.locationUrl.trim() || null,
        }),
      }
    )

    if (!response.ok) {
      const message = await response.text()
      throw new Error(message || labels.loadError)
    }

    await loadTasks()
    forceCloseTaskModal()
    showSuccessNotice(labels.saveSuccess)
  } catch (error) {
    taskFormError.value = error instanceof Error ? error.message : labels.loadError
  } finally {
    isSavingTask.value = false
  }
}

const deleteTask = async (): Promise<void> => {
  if (!editingTaskId.value) return
  if (!window.confirm(labels.deleteConfirm)) return

  isDeletingTask.value = true
  try {
    const response = await fetch(`http://localhost:8080/api/tasks/${editingTaskId.value}`, {
      method: 'DELETE',
      credentials: 'include',
    })

    if (!response.ok) throw new Error(labels.loadError)

    await loadTasks()
    forceCloseTaskModal()
    showSuccessNotice(labels.deleteSuccess)
  } catch (error) {
    taskFormError.value = error instanceof Error ? error.message : labels.loadError
  } finally {
    isDeletingTask.value = false
  }
}

watch([selectedYear, selectedMonth], () => {
  void loadTasks()
})

onMounted(() => {
  resetTaskForm()
  void loadTasks()
})
</script>

<template>
  <section class="task-list-page">
    <header class="page-header">
      <div>
        <h1>{{ labels.pageTitle }}</h1>
        <p>{{ labels.pageDescription }}</p>
      </div>
      <button class="create-button" type="button" @click="openCreateModal">
        {{ labels.addTask }}
      </button>
    </header>

    <section class="toolbar">
      <label class="toolbar-field">
        <span>{{ labels.year }}</span>
        <select v-model="selectedYear">
          <option v-for="year in yearOptions" :key="year" :value="String(year)">
            {{ year }}
          </option>
        </select>
      </label>

      <label class="toolbar-field">
        <span>{{ labels.month }}</span>
        <select v-model="selectedMonth">
          <option v-for="month in 12" :key="month" :value="String(month)">
            {{ month }}
          </option>
        </select>
      </label>

      <label class="toolbar-field toolbar-field-wide">
        <span>{{ labels.keyword }}</span>
        <input v-model.trim="keyword" type="text" :placeholder="labels.keywordPlaceholder" />
      </label>

      <label class="toolbar-field">
        <span>{{ labels.status }}</span>
        <select v-model="statusFilter">
          <option value="all">{{ labels.all }}</option>
          <option value="open">{{ labels.open }}</option>
          <option value="done">{{ labels.done }}</option>
        </select>
      </label>

      <label class="toolbar-field">
        <span>{{ labels.priority }}</span>
        <select v-model="priorityFilter">
          <option value="all">{{ labels.priorityAll }}</option>
          <option value="high">{{ labels.priorityHigh }}</option>
          <option value="medium">{{ labels.priorityMedium }}</option>
          <option value="low">{{ labels.priorityLow }}</option>
        </select>
      </label>

      <label class="toolbar-field">
        <span>{{ labels.sort }}</span>
        <select v-model="sortKey">
          <option value="dueAsc">{{ labels.sortDueAsc }}</option>
          <option value="startAsc">{{ labels.sortStartAsc }}</option>
          <option value="updatedDesc">{{ labels.sortUpdatedDesc }}</option>
          <option value="priorityDesc">{{ labels.sortPriorityDesc }}</option>
        </select>
      </label>
    </section>

    <section class="summary-cards">
      <article class="summary-card">
        <span>{{ labels.total }}</span>
        <strong>{{ tasks.length }}</strong>
      </article>
      <article class="summary-card">
        <span>{{ labels.open }}</span>
        <strong>{{ openCount }}</strong>
      </article>
      <article class="summary-card">
        <span>{{ labels.done }}</span>
        <strong>{{ doneCount }}</strong>
      </article>
    </section>

    <section class="list-panel">
      <div class="list-head">
        <span>{{ labels.rowTitle }}</span>
        <span>{{ labels.rowStartAt }}</span>
        <span>{{ labels.rowDueAt }}</span>
        <span>{{ labels.rowPriority }}</span>
        <span>{{ labels.rowStatus }}</span>
        <span>{{ labels.rowMeeting }}</span>
      </div>

      <div class="list-body">
        <div v-if="isLoadingTasks" class="state-message">{{ labels.loading }}</div>
        <div v-else-if="taskLoadError" class="state-message state-error">{{ taskLoadError }}</div>
        <div v-else-if="filteredTasks.length === 0" class="state-message">{{ labels.empty }}</div>

        <button
          v-for="task in filteredTasks"
          v-else
          :key="task.id"
          type="button"
          class="list-row"
          @click="openEditModal(task)"
        >
          <strong class="task-title">{{ task.title }}</strong>
          <span>{{ formatDateTime(task.startAt, task.allDay) }}</span>
          <span>{{ formatDateTime(task.dueAt, task.allDay) }}</span>
          <span>
            <span class="priority-badge" :class="`priority-${task.priority}`">
              {{ formatPriority(task.priority) }}
            </span>
          </span>
          <span>
            <span class="status-badge" :class="`status-${task.status}`">
              {{ formatStatus(task.status) }}
            </span>
          </span>
          <span class="meeting-cell">
            <button
              v-if="task.locationUrl"
              type="button"
              class="meeting-button"
              @click.stop="openMeetingLink(task.locationUrl)"
            >
              {{ labels.joinMeeting }}
            </button>
            <span v-else class="meeting-placeholder">{{ labels.no }}</span>
          </span>
        </button>
      </div>
    </section>

    <transition name="toast">
      <p v-if="successNotice" class="success-toast">{{ successNotice }}</p>
    </transition>

    <div v-if="isTaskModalOpen" class="modal-overlay" @click.self="forceCloseTaskModal">
      <section class="task-modal">
        <header class="task-modal-head">
          <h3>{{ modalTitle }}</h3>
          <button type="button" class="close-button" :aria-label="labels.close" @click="forceCloseTaskModal">&times;</button>
        </header>

        <form class="task-form" @submit.prevent="saveTask">
          <label class="task-row">
            <span>{{ labels.title }}</span>
            <input v-model.trim="taskForm.title" type="text" />
          </label>

          <label class="task-row">
              <span>{{ labels.startAt }}</span>
              <div class="task-datetime-fields">
                <input v-model="taskForm.startDate" type="date" />
                <input v-model="taskForm.startTime" type="time" :disabled="taskForm.allDay" />
              </div>
          </label>

          <label class="task-row">
              <span>{{ labels.dueAt }}</span>
              <div class="task-datetime-fields">
                <input v-model="taskForm.dueDate" type="date" />
                <input v-model="taskForm.dueTime" type="time" :disabled="taskForm.allDay" />
              </div>
          </label>

          <div class="task-row task-row-checkbox">
            <span>{{ labels.allDay }}</span>
            <label class="checkbox-field">
              <input v-model="taskForm.allDay" type="checkbox" />
              <span>終日として扱う</span>
            </label>
          </div>

          <label class="task-row">
              <span>{{ labels.priority }}</span>
              <select v-model="taskForm.priority">
                <option value="low">{{ labels.priorityLow }}</option>
                <option value="medium">{{ labels.priorityMedium }}</option>
                <option value="high">{{ labels.priorityHigh }}</option>
              </select>
          </label>

          <label class="task-row">
              <span>{{ labels.status }}</span>
              <select v-model="taskForm.status">
                <option value="todo">{{ labels.statusTodo }}</option>
                <option value="doing">{{ labels.statusDoing }}</option>
                <option value="done">{{ labels.statusDone }}</option>
              </select>
          </label>

          <label class="task-row">
            <span>{{ labels.locationUrl }}</span>
            <input v-model.trim="taskForm.locationUrl" type="url" :placeholder="labels.locationPlaceholder" />
          </label>

          <label class="task-row task-row-detail">
            <span>{{ labels.detail }}</span>
            <textarea v-model.trim="taskForm.detail" rows="5" />
          </label>

          <p v-if="taskFormError" class="form-error">{{ taskFormError }}</p>

          <footer class="task-actions">
          <button
            v-if="isEditingTask"
            type="button"
            class="button-danger"
            :disabled="isSavingTask || isDeletingTask"
            @click="deleteTask"
          >
            {{ deleteLabel }}
          </button>
          <button
            type="button"
            class="button-secondary"
            :disabled="isSavingTask || isDeletingTask"
            @click="forceCloseTaskModal"
          >
            {{ labels.cancel }}
          </button>
          <button
            type="submit"
            class="button-primary"
            :disabled="isSavingTask || isDeletingTask"
          >
            {{ submitLabel }}
          </button>
        </footer>
        </form>
      </section>
    </div>
  </section>
</template>

<style scoped>
.task-list-page {
  width: min(1240px, calc(100% - 48px));
  margin: 0 auto;
  color: #2f2c28;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: end;
  gap: 16px;
  margin-bottom: 18px;
}

.page-header h1 {
  margin: 0;
  font-size: 34px;
  line-height: 1.1;
}

.page-header p {
  margin: 8px 0 0;
  color: #5d564e;
}

.create-button,
.primary-button,
.meeting-button {
  border: 1px solid rgba(129, 105, 51, 0.8);
  background: #e8d9ab;
  color: #2f2c28;
  border-radius: 12px;
  cursor: pointer;
}

.create-button {
  padding: 12px 18px;
  font-size: 16px;
  font-weight: 700;
}

.toolbar {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 18px;
}

.toolbar-field {
  display: grid;
  gap: 6px;
  font-size: 13px;
}

.toolbar-field-wide {
  grid-column: span 2;
}

.toolbar-field span {
  font-weight: 700;
}

.toolbar-field input,
.toolbar-field select {
  width: 100%;
  border: 1px solid rgba(129, 105, 51, 0.25);
  border-radius: 10px;
  padding: 10px 12px;
  font: inherit;
  background: rgba(250, 247, 239, 0.96);
}

.summary-cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 18px;
}

.summary-card {
  border: 1px solid rgba(129, 105, 51, 0.24);
  border-radius: 14px;
  padding: 14px 16px;
  background: rgba(252, 249, 241, 0.96);
  display: grid;
  gap: 8px;
}

.summary-card span {
  color: #675f56;
  font-size: 13px;
}

.summary-card strong {
  font-size: 30px;
  line-height: 1;
}

.list-panel {
  border: 1px solid rgba(129, 105, 51, 0.26);
  border-radius: 18px;
  overflow: hidden;
  background: rgba(252, 249, 241, 0.96);
}

.list-body {
  max-height: 560px;
  overflow-y: auto;
}

.list-head,
.list-row {
  display: grid;
  grid-template-columns: 1.7fr 1fr 1fr 110px 110px 150px;
  gap: 12px;
  align-items: center;
  padding: 14px 18px;
}

.list-head {
  background: rgba(195, 202, 151, 0.88);
  font-size: 13px;
  font-weight: 700;
}

.list-row {
  width: 100%;
  border: none;
  border-top: 1px solid rgba(129, 105, 51, 0.14);
  text-align: left;
  background: transparent;
  cursor: pointer;
  font: inherit;
}

.list-row:hover {
  background: rgba(129, 105, 51, 0.06);
}

.task-title {
  font-size: 16px;
}

.priority-badge,
.status-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 68px;
  padding: 6px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.priority-high {
  background: rgba(208, 113, 54, 0.16);
  color: #ae4c17;
}

.priority-medium {
  background: rgba(72, 141, 219, 0.16);
  color: #2f69a8;
}

.priority-low {
  background: rgba(67, 149, 99, 0.16);
  color: #2d7a4b;
}

.status-todo {
  background: rgba(72, 141, 219, 0.16);
  color: #2f69a8;
}

.status-doing {
  background: rgba(128, 97, 199, 0.16);
  color: #6546a5;
}

.status-done {
  background: rgba(109, 109, 109, 0.16);
  color: #565656;
}

.meeting-cell {
  display: flex;
  justify-content: flex-start;
}

.meeting-button {
  padding: 8px 12px;
  font-size: 13px;
  font-weight: 700;
}

.meeting-placeholder {
  color: #766e65;
}

.state-message {
  padding: 24px 18px;
  color: #5b534b;
}

.state-error,
.form-error {
  color: #c43b31;
}

.modal-overlay {
  position: fixed;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 16px;
  background: rgba(0, 0, 0, 0.35);
  z-index: 50;
}

.task-modal {
  width: min(760px, 92vw);
  max-height: 88vh;
  overflow-y: auto;
  background: #f6f7f9;
  border: 1px solid rgba(47, 44, 40, 0.28);
  border-radius: 12px;
}

.task-modal-head {
  min-height: 56px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid rgba(47, 44, 40, 0.2);
}

.task-modal-head h3 {
  margin: 0;
  font-size: 24px;
  color: #2f2c28;
}

.close-button {
  width: 32px;
  height: 32px;
  border: 1px solid rgba(47, 44, 40, 0.3);
  border-radius: 8px;
  background: #fff;
  color: #2f2c28;
  font-size: 22px;
  line-height: 1;
  cursor: pointer;
}

.task-form {
  padding: 16px 18px 18px;
  display: grid;
  gap: 12px;
}

.task-row {
  display: grid;
  grid-template-columns: 160px 1fr;
  gap: 12px;
  align-items: center;
}

.task-row span {
  color: #2f2c28;
  font-size: 14px;
}

.task-row input,
.task-row select,
.task-row textarea {
  width: 100%;
  border: 1px solid rgba(47, 44, 40, 0.3);
  border-radius: 8px;
  background: #fff;
  font: inherit;
  color: #2f2c28;
  padding: 8px 10px;
}

.task-datetime-fields {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px;
  gap: 10px;
}

.task-datetime-fields input:disabled {
  background: rgba(47, 44, 40, 0.08);
  color: rgba(47, 44, 40, 0.6);
  cursor: not-allowed;
}

.task-row-checkbox {
  align-items: center;
}

.checkbox-field {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #2f2c28;
  font-size: 14px;
}

.checkbox-field input {
  width: 18px;
  height: 18px;
  margin: 0;
}

.task-row-detail {
  align-items: start;
}

.task-row textarea {
  min-height: 120px;
  resize: vertical;
}

.task-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 6px;
}

.button-secondary,
.button-primary,
.button-danger {
  min-width: 110px;
  height: 38px;
  border-radius: 8px;
  font: inherit;
  cursor: pointer;
}

.button-secondary {
  border: 1px solid rgba(47, 44, 40, 0.4);
  background: #fff;
  color: #2f2c28;
}

.button-primary {
  border: none;
  background: #2f97ee;
  color: #fff;
}

.button-danger {
  border: none;
  background: #d95858;
  color: #fff;
}

.button-secondary:disabled,
.button-primary:disabled,
.button-danger:disabled {
  opacity: 0.7;
  cursor: wait;
}

.success-toast {
  position: fixed;
  top: 86px;
  left: 50%;
  transform: translateX(-50%);
  padding: 10px 16px;
  border-radius: 999px;
  background: rgba(44, 118, 74, 0.92);
  color: #fff;
  box-shadow: 0 10px 22px rgba(29, 24, 18, 0.18);
  z-index: 60;
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, -8px);
}

@media (max-width: 1100px) {
  .toolbar {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .toolbar-field-wide {
    grid-column: span 2;
  }

  .list-head,
  .list-row {
    grid-template-columns: 1.6fr 1fr 1fr 90px 90px 120px;
    font-size: 13px;
  }
}

@media (max-width: 800px) {
  .task-list-page {
    width: calc(100% - 24px);
  }

  .page-header {
    flex-direction: column;
    align-items: stretch;
  }

  .summary-cards,
  .form-grid {
    grid-template-columns: 1fr;
  }

  .list-head {
    display: none;
  }

  .list-row {
    grid-template-columns: 1fr;
    gap: 8px;
  }

  .meeting-cell {
    justify-content: flex-start;
  }
}
</style>
