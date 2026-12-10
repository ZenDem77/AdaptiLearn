export const resources = [
  {
    key: 'users',
    roles: [],
    label: 'Users',
    singular: 'User',
    description: 'Manage student and teacher accounts.',
    endpoint: '/users',
    createEndpoint: '/users/register',
    columns: [
      { key: 'firstName', label: 'First name' },
      { key: 'lastName', label: 'Last name' },
      { key: 'email', label: 'Email' },
      { key: 'role', label: 'Role' },
      { key: 'rewardPoints', label: 'Points' },
    ],
    fields: [
      { key: 'firstName', label: 'First name', required: true },
      { key: 'lastName', label: 'Last name', required: true },
      { key: 'email', label: 'Email', type: 'email', required: true },
      { key: 'password', label: 'Password', type: 'password', requiredOnCreate: true, help: 'Leave blank when editing to keep the current password.' },
      { key: 'role', label: 'Role', type: 'select', options: ['STUDENT', 'TEACHER'], required: true },
      { key: 'rewardPoints', label: 'Reward points', type: 'number', min: 0, required: true },
    ],
    title: (row) => row.fullName,
  },
  {
    key: 'classrooms',
    roles: ['TEACHER'],
    label: 'Classrooms',
    singular: 'Classroom',
    description: 'Organize learners into subject-based classrooms.',
    endpoint: '/classrooms',
    columns: [
      { key: 'name', label: 'Classroom' },
      { key: 'subject', label: 'Subject' },
      { key: 'joinCode', label: 'Join code' },
    ],
    fields: [
      { key: 'name', label: 'Classroom name', required: true },
      { key: 'subject', label: 'Subject', required: true },
      { key: 'joinCode', label: 'Join code', required: true },
      { key: 'studentIds', label: 'Enrolled students', type: 'multiRelation', source: 'users', filter: (user) => user.role === 'STUDENT', help: 'Hold Ctrl or Command to select more than one student.' },
    ],
    title: (row) => row.name,
  },
  {
    key: 'lessons',
    roles: ['TEACHER'],
    label: 'Lessons',
    singular: 'Lesson',
    description: 'Create and update learning materials.',
    endpoint: '/lessons',
    columns: [
      { key: 'title', label: 'Lesson' },
      { key: 'teacher.fullName', label: 'Teacher' },
      { key: 'description', label: 'Description' },
    ],
    fields: [
      { key: 'title', label: 'Title', required: true },
      { key: 'description', label: 'Short description', type: 'textarea' },
      { key: 'content', label: 'Lesson content', type: 'textarea', rows: 5 },
      { key: 'classroomId', label: 'Classroom', type: 'relation', source: 'classrooms', required: true },
    ],
    title: (row) => row.title,
  },
  {
    key: 'quizzes',
    roles: ['TEACHER'],
    label: 'Quizzes',
    singular: 'Quiz',
    description: 'Create lesson quizzes, edit unpublished drafts, and publish them when they are ready.',
    endpoint: '/quizzes',
    columns: [
      { key: 'title', label: 'Quiz' },
      { key: 'lesson.title', label: 'Lesson' },
      { key: 'published', label: 'Status' },
      { key: 'createdAt', label: 'Created' },
    ],
    fields: [
      { key: 'title', label: 'Title', required: true },
      { key: 'lessonId', label: 'Lesson', type: 'relation', source: 'lessons', required: true },
      {
        key: 'adaptiveRuleId',
        label: 'Adaptive rule',
        type: 'relation',
        source: 'adaptiveRules',
        initialValue: '',
        placeholder: 'Choose an adaptive rule',
        placeholderDisabled: true,
        required: true,
        help: 'The selected rule is saved with this quiz. Deleting a rule switches its quizzes to the default.',
      },
    ],
    title: (row) => row.title,
  },
  {
    key: 'adaptiveRules',
    roles: ['TEACHER'],
    label: 'Adaptive rules',
    singular: 'Adaptive rule',
    description: 'Create score ranges that recommend a lower, the same, or a harder difficulty for a learner’s next attempt.',
    endpoint: '/adaptive-rules',
    columns: [
      { key: 'name', label: 'Rule' },
      { key: 'lowerThreshold', label: 'Below this score: lower (%)' },
      { key: 'upperThreshold', label: 'Above this score: harder (%)' },
    ],
    fields: [
      { key: 'name', label: 'Rule name', required: true },
      { key: 'lowerThreshold', label: 'Lower cutoff (%)', type: 'number', min: 0, max: 100, step: 0.1, required: true, help: 'Scores below this cutoff move the learner down one difficulty level.' },
      { key: 'upperThreshold', label: 'Harder cutoff (%)', type: 'number', min: 0, max: 100, step: 0.1, required: true, help: 'Scores above this cutoff move the learner up one difficulty level. Scores between the cutoffs stay at the same level.' },
    ],
    title: (row) => row.name,
  },
  {
    key: 'questions',
    roles: ['TEACHER'],
    label: 'Questions',
    singular: 'Question',
    description: 'Write multiple-choice questions and set their difficulty.',
    endpoint: '/questions',
    columns: [
      { key: 'text', label: 'Question' },
      { key: 'quiz.title', label: 'Quiz' },
      { key: 'skillTag', label: 'Skill' },
      { key: 'gradeBand', label: 'Grade band' },
      { key: 'difficulty', label: 'Difficulty' },
    ],
    fields: [
      { key: 'text', label: 'Question', type: 'textarea', rows: 3, required: true },
      { key: 'options', label: 'Answer options', type: 'options', help: 'Enter one option per line.' },
      { key: 'correctAnswer', label: 'Correct answer', type: 'answer-option', required: true },
      { key: 'skillTag', label: 'Skill tag' },
      { key: 'gradeBand', label: 'Grade band', help: 'For example, Grades 6-8.' },
      { key: 'difficulty', label: 'Difficulty', type: 'select', options: ['EASY', 'MEDIUM', 'HARD'], required: true },
      { key: 'quizId', label: 'Quiz', type: 'relation', source: 'quizzes', required: true },
    ],
    title: (row) => row.text,
  },
  {
    key: 'progress',
    roles: ['STUDENT'],
    label: 'Progress',
    singular: 'Progress record',
    description: 'Review learner progress by lesson.',
    endpoint: '/progress',
    columns: [
      { key: 'user.fullName', label: 'Learner' },
      { key: 'lesson.title', label: 'Lesson' },
      { key: 'status', label: 'Status' },
      { key: 'skillLevel', label: 'Skill level' },
    ],
    fields: [
      { key: 'userId', label: 'Learner', type: 'relation', source: 'users', filter: (user) => user.role === 'STUDENT', required: true },
      { key: 'lessonId', label: 'Lesson', type: 'relation', source: 'lessons', required: true },
      { key: 'status', label: 'Status', required: true },
      { key: 'skillLevel', label: 'Skill level (%)', type: 'number', min: 0, max: 100, required: true },
      { key: 'completionTime', label: 'Time spent (seconds)', type: 'number', min: 0, required: true },
    ],
    title: (row) => `${row.user?.fullName ?? 'Learner'} - ${row.lesson?.title ?? 'Lesson'}`,
  },
  {
    key: 'attempts',
    roles: ['STUDENT'],
    label: 'Quiz attempts',
    singular: 'Quiz attempt',
    description: 'Review quiz submissions and recorded results.',
    endpoint: '/attempts',
    columns: [
      { key: 'student.fullName', label: 'Learner' },
      { key: 'quiz.title', label: 'Quiz' },
      { key: 'difficulty', label: 'Difficulty' },
      { key: 'scorePercent', label: 'Score' },
      { key: 'submittedAt', label: 'Submitted' },
    ],
    fields: [
      { key: 'studentId', label: 'Learner', type: 'relation', source: 'users', filter: (user) => user.role === 'STUDENT', required: true },
      { key: 'quizId', label: 'Quiz', type: 'relation', source: 'quizzes', required: true },
      { key: 'difficulty', label: 'Difficulty', type: 'select', options: ['EASY', 'MEDIUM', 'HARD'], required: true },
      { key: 'completionTimeSeconds', label: 'Time taken (seconds)', type: 'number', min: 0, required: true },
      { key: 'answers', label: 'Answers', type: 'answers', help: 'Choose an answer for each question at the selected difficulty.' },
    ],
    title: (row) => row.quiz?.title ?? 'Quiz attempt',
  },
  {
    key: 'notifications',
    roles: [],
    label: 'Notifications',
    singular: 'Notification',
    description: 'Manage messages sent to learners and teachers.',
    endpoint: '/notifications',
    columns: [
      { key: 'user.fullName', label: 'Recipient' },
      { key: 'message', label: 'Message' },
      { key: 'type', label: 'Type' },
      { key: 'isRead', label: 'Read' },
      { key: 'createdAt', label: 'Created' },
    ],
    fields: [
      { key: 'userId', label: 'Recipient', type: 'relation', source: 'users', required: true },
      { key: 'message', label: 'Message', type: 'textarea', required: true },
      { key: 'type', label: 'Type', required: true },
      { key: 'isRead', label: 'Already read', type: 'checkbox' },
    ],
    title: (row) => row.message,
  },
]

export function resourcesForRole(role) {
  return resources.filter((resource) => resource.roles.includes(role))
}

export const EMPTY_RECORDS = []

export const initialFormValue = (field) => {
  if (field.initialValue !== undefined) return field.initialValue
  if (field.type === 'checkbox') return false
  if (field.type === 'number') return 0
  if (field.type === 'options') return ''
  if (field.type === 'multiRelation') return []
  if (field.type === 'answers') return {}
  return ''
}

export function valueAtPath(object, path) {
  return path.split('.').reduce((value, part) => value?.[part], object)
}

export function displayValue(value, column) {
  if (value == null || value === '') return '-'
  if (column.key === 'isRead') return value ? 'Yes' : 'No'
  if (column.key === 'published') return value ? 'Published' : 'Draft'
  if (column.key === 'scorePercent' || column.key === 'skillLevel') return `${value}%`
  if (column.key.endsWith('At')) return new Date(value).toLocaleString()
  return String(value)
}
