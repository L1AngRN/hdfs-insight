import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, resolve } from 'node:path'

const __dirname = dirname(fileURLToPath(import.meta.url))
const srcRoot = resolve(__dirname, '../src')

function readSource(relativePath) {
  return readFileSync(resolve(srcRoot, relativePath), 'utf8')
}

function assertIncludes(source, expected, message) {
  if (!source.includes(expected)) {
    throw new Error(`${message}\nExpected to find: ${expected}`)
  }
}

function assertMatches(source, pattern, message) {
  if (!pattern.test(source)) {
    throw new Error(`${message}\nExpected pattern: ${pattern}`)
  }
}

function assertNotIncludes(source, unexpected, message) {
  if (source.includes(unexpected)) {
    throw new Error(`${message}\nUnexpected content: ${unexpected}`)
  }
}

const directoryAnalysisView = readSource('features/hdfs-file-query/views/HdfsDirectoryAnalysisView.vue')
const fileBrowserView = readSource('features/hdfs-file-query/views/HdfsFileBrowserView.vue')
const hdfsPathPicker = readSource('shared/components/hdfs/HdfsPathPicker.vue')

assertIncludes(
  directoryAnalysisView,
  "import HdfsPathPicker from '@/shared/components/hdfs/HdfsPathPicker.vue'",
  'Directory analysis page should reuse the shared HDFS path picker.',
)
assertMatches(
  directoryAnalysisView,
  /<HdfsPathPicker[\s\S]*v-model="form\.path"[\s\S]*mode="directory"[\s\S]*start-path="\/course\/logs"/,
  'Directory analysis page should let users pick a directory from HDFS instead of using a primary text field.',
)
assertMatches(
  directoryAnalysisView,
  /<button type="submit" class="primary-action" :disabled="loading \|\| !form\.path">/,
  'Start analysis button should stay disabled until a directory is selected.',
)
assertNotIncludes(
  directoryAnalysisView,
  '当前分析目录',
  'Directory analysis page should not duplicate the selected path outside the picker.',
)
assertNotIncludes(
  directoryAnalysisView,
  'selected-directory',
  'Directory analysis page should keep path display inside the shared picker only.',
)
assertIncludes(
  directoryAnalysisView,
  '历史分析记录',
  'Directory analysis page should render a directory history panel.',
)
assertIncludes(
  directoryAnalysisView,
  "import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'",
  'Directory analysis page should use the metadata history API.',
)
assertMatches(
  directoryAnalysisView,
  /getHistory\('directory', normalizePath\(form\.path\), 5\)/,
  'Directory analysis page should query recent directory history for the selected path.',
)
assertNotIncludes(
  directoryAnalysisView,
  'watch(\n  () => form.path',
  'Directory analysis page should not auto-query HBase history when the selected path changes.',
)
assertMatches(
  directoryAnalysisView,
  /if \(task\.value\.status === 'SUCCESS'\) \{\s*void loadDirectoryHistory\(\)\s*\}/,
  'Directory analysis page should refresh history after a successful analysis task.',
)
assertNotIncludes(
  directoryAnalysisView,
  '等待生成目录体检报告',
  'Directory analysis page should not render the waiting empty-state panel.',
)
assertNotIncludes(
  hdfsPathPicker,
  '清空选择',
  'HDFS path picker should not show a separate clear-selection button.',
)
assertMatches(
  hdfsPathPicker,
  /item\.path === modelValue \? '取消' : '选择'/,
  'HDFS path picker should turn the selected row action into a cancel button.',
)
assertMatches(
  hdfsPathPicker,
  /function selectPath\(path: string\) \{\s*emit\('update:modelValue', path === props\.modelValue \? '' : path\)\s*\}/,
  'HDFS path picker row action should toggle the selected path without a separate clear action.',
)
assertNotIncludes(
  hdfsPathPicker,
  "props.mode === 'directory' ? normalizePath(value) : directoryFromPath(value)",
  'Directory mode model updates should not navigate into the selected directory.',
)
assertMatches(
  fileBrowserView,
  /v-if="item\.type === 'DIRECTORY'"[\s\S]*:to="`\/files\/analysis\?path=\$\{encodeURIComponent\(item\.path\)\}`"[\s\S]*>\s*目录分析\s*<\/RouterLink>/,
  'File browser should expose a per-directory directory analysis action.',
)
