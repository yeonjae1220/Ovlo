import assert from 'node:assert/strict'
import { reportContents } from '../src/utils/reportContents.ts'

const body = [
  '# Report title',
  '## Housing **and** [food](https://university.example)',
  '### Wi-Fi and `SIM`',
  '```markdown',
  '## It looks like a heading',
  '```',
  '> ## Quoted heading',
  '## Housing **and** [food](https://university.example)',
  '',
  'Sources',
  '-------',
].join('\n')

assert.deepEqual(reportContents(body), [
  { id: 'report-section-2', title: 'Housing and food', depth: 2 },
  { id: 'report-section-3', title: 'Wi-Fi and SIM', depth: 3 },
  { id: 'report-section-8', title: 'Housing and food', depth: 2 },
  { id: 'report-section-10', title: 'Sources', depth: 2 },
])
assert.deepEqual(reportContents(''), [])
assert.deepEqual(reportContents('##'), [])
console.log('Report contents checks passed')
