import type { Role } from '../types/domain'

export interface NavItem {
  path: string
  label: string
  roles: Role[]
}

export const NAV: NavItem[] = [
  { path: '/workbench', label: '工作台', roles: ['REGULATOR', 'ADMIN'] },
  { path: '/tasks', label: '今日报送', roles: ['STORE', 'REGULATOR', 'ADMIN'] },
  { path: '/inspections', label: '现场巡检', roles: ['INSPECTOR', 'REGULATOR', 'ADMIN'] },
  { path: '/tickets', label: '工单', roles: ['REGULATOR', 'STORE', 'INSPECTOR', 'ADMIN'] },
  { path: '/admin', label: '规则与档案', roles: ['REGULATOR', 'ADMIN'] },
  { path: '/ledger', label: '价格台账', roles: ['REGULATOR', 'ADMIN', 'STORE'] },
  { path: '/stats', label: '报表统计', roles: ['REGULATOR', 'ADMIN', 'STORE'] },
]

export const homeFor = (role?: string) =>
  role === 'STORE' ? '/tasks' : role === 'INSPECTOR' ? '/inspections' : '/workbench'
