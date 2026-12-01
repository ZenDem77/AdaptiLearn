import { useCallback, useEffect, useState } from 'react'
import { request } from './api'

function formatPercent(value) {
  return value == null ? '—' : `${Math.round(value)}%`
}

function statusLabel(status) {
  if (status === 'AT_RISK') return 'Needs support'
  if (status === 'NO_ACTIVITY') return 'No activity'
  return 'On track'
}

export default function TeacherPerformancePanel({ embedded = false }) {
  const [performance, setPerformance] = useState(null)
  const [selectedClassroom, setSelectedClassroom] = useState('all')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const loadPerformance = useCallback(() => {
    return request('/teacher/performance')
      .then((data) => {
        setPerformance(data)
        setError('')
      })
      .catch((loadError) => {
        setError(loadError.message)
      })
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    void loadPerformance()
  }, [loadPerformance])

  const retryPerformance = () => {
    setLoading(true)
    setError('')
    void loadPerformance()
  }

  const classrooms = performance?.classrooms ?? []
  const activeClassroom = selectedClassroom === 'all'
    ? null
    : classrooms.find((classroom) => String(classroom.id) === selectedClassroom)
  const visibleClassrooms = activeClassroom ? [activeClassroom] : classrooms
  const students = visibleClassrooms.flatMap((classroom) => classroom.students)
  const attemptsCount = visibleClassrooms.reduce((sum, classroom) => sum + classroom.attemptsCount, 0)
  const averageScore = students.filter((student) => student.averageScore != null)
  const classAverage = averageScore.length
    ? averageScore.reduce((sum, student) => sum + student.averageScore, 0) / averageScore.length
    : null
  const atRiskCount = students.filter((student) => student.status === 'AT_RISK').length
  const inactiveCount = students.filter((student) => student.status === 'NO_ACTIVITY').length
  const Heading = embedded ? 'h2' : 'h1'

  return (
    <section className="teacher-performance" aria-labelledby="teacher-performance-title" aria-busy={loading}>
      <header className="teacher-performance-heading">
        <div>
          <p className="eyebrow">LEARNER INSIGHTS</p>
          <Heading id="teacher-performance-title">Class performance</Heading>
          <p className="page-description">See quiz results and lesson progress to know who may need extra support.</p>
        </div>
        <label className="performance-filter">
          <span>Class</span>
          <select
            aria-label="Filter performance by class"
            value={selectedClassroom}
            onChange={(event) => setSelectedClassroom(event.target.value)}
            disabled={loading || classrooms.length === 0}
          >
            <option value="all">All classes</option>
            {classrooms.map((classroom) => (
              <option key={classroom.id} value={classroom.id}>{classroom.name}</option>
            ))}
          </select>
        </label>
      </header>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
          <button type="button" className="text-button" onClick={retryPerformance}>Retry</button>
        </div>
      )}

      <div className="performance-stats" aria-label="Class performance summary">
        <article className="performance-stat">
          <span>Classes</span>
          <strong>{loading ? '…' : visibleClassrooms.length}</strong>
        </article>
        <article className="performance-stat">
          <span>Students</span>
          <strong>{loading ? '…' : students.length}</strong>
        </article>
        <article className="performance-stat">
          <span>Average quiz score</span>
          <strong>{loading ? '…' : formatPercent(classAverage)}</strong>
          <small>{attemptsCount} submitted attempt{attemptsCount === 1 ? '' : 's'}</small>
        </article>
        <article className="performance-stat performance-stat-alert">
          <span>Needs support</span>
          <strong>{loading ? '…' : atRiskCount}</strong>
          <small>{inactiveCount} with no recorded activity</small>
        </article>
      </div>

      {loading ? (
        <section className="panel performance-message" role="status">Loading class performance…</section>
      ) : !error && classrooms.length === 0 ? (
        <section className="panel performance-message">
          <h2>No classes to report yet</h2>
          <p>Class performance appears here after you are assigned lessons in a classroom.</p>
        </section>
      ) : !error && students.length === 0 ? (
        <section className="panel performance-message">
          <h2>No learners in this class yet</h2>
          <p>Add students to the classroom to see their performance here.</p>
        </section>
      ) : !error && (
        <div className="performance-class-list">
          {visibleClassrooms.map((classroom) => (
            <section className="panel performance-class" key={classroom.id}>
              <header className="performance-class-heading">
                <div>
                  <h2>{classroom.name}</h2>
                  <p>{classroom.subject} · {classroom.studentCount} students · {formatPercent(classroom.averageScore)} class average</p>
                </div>
                <span className="performance-class-alert">
                  {classroom.atRiskCount} need{classroom.atRiskCount === 1 ? 's' : ''} support
                </span>
              </header>
              <div className="table-scroll">
                <table className="performance-table">
                  <thead>
                    <tr>
                      <th scope="col">Student</th>
                      <th scope="col">Average quiz score</th>
                      <th scope="col">Lesson skill</th>
                      <th scope="col">Attempts</th>
                      <th scope="col">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {classroom.students.map((student) => (
                      <tr key={student.id} className={student.status === 'AT_RISK' ? 'performance-row-at-risk' : ''}>
                        <td>
                          <strong>{student.name}</strong>
                          <small>{student.email}</small>
                        </td>
                        <td>{formatPercent(student.averageScore)}</td>
                        <td>{formatPercent(student.averageSkill)}</td>
                        <td>{student.attemptsCount}</td>
                        <td>
                          <span className={`performance-status performance-status-${student.status.toLowerCase().replace('_', '-')}`}>
                            {statusLabel(student.status)}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <p className="performance-note">Learners averaging below 60% in quiz scores or lesson skill are marked as needing support.</p>
            </section>
          ))}
        </div>
      )}
    </section>
  )
}