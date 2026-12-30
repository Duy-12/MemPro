export type Route =
  | { name: 'sign-in' }
  | { name: 'sign-up' }
  | { name: 'forgot-password' }
  | { name: 'dashboard' }
  | { name: 'upload'; courseId: string }
  | { name: 'skill-tree'; courseId: string }
  | { name: 'ai-settings' }
  | { name: 'review-queue' }
  | { name: 'learn'; nodeId: string }

export function routeToHash(route: Route): string {
  switch (route.name) {
    case 'sign-in': return '#/sign-in'
    case 'sign-up': return '#/sign-up'
    case 'forgot-password': return '#/forgot-password'
    case 'dashboard': return '#/courses'
    case 'upload': return `#/courses/${route.courseId}/upload`
    case 'skill-tree': return `#/courses/${route.courseId}/path`
    case 'ai-settings': return '#/ai-settings'
    case 'review-queue': return '#/review'
    case 'learn': return `#/learn/${route.nodeId}`
  }
}

export function parseHash(hash: string): Route {
  const path = hash.replace(/^#/, '') || '/courses'
  const parts = path.split('/').filter(Boolean)
  if (parts[0] === 'sign-in') return { name: 'sign-in' }
  if (parts[0] === 'sign-up') return { name: 'sign-up' }
  if (parts[0] === 'forgot-password') return { name: 'forgot-password' }
  if (parts[0] === 'ai-settings') return { name: 'ai-settings' }
  if (parts[0] === 'review') return { name: 'review-queue' }
  if (parts[0] === 'learn' && parts[1]) return { name: 'learn', nodeId: parts[1] }
  if (parts[0] === 'courses' && parts[1] && parts[2] === 'upload') return { name: 'upload', courseId: parts[1] }
  if (parts[0] === 'courses' && parts[1]) return { name: 'skill-tree', courseId: parts[1] }
  return { name: 'dashboard' }
}

export type Navigate = (route: Route) => void
