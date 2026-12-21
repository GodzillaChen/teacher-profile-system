// @author skye17
// CSV 导出：统一 BOM 与转义规则，避免各页面自己拼 Blob 时出现 Excel 乱码

function cell(value) {
    const text = value === null || value === undefined ? '' : String(value)
    return /[",\r\n]/.test(text) ? '"' + text.replace(/"/g, '""') + '"' : text
}

/**
 * 下载 CSV
 * @param {string} filename 文件名（不含扩展名）
 * @param {string[]} header 表头
 * @param {Array<Array>} rows 数据行
 */
export function downloadCsv(filename, header, rows) {
    const lines = [header.map(cell).join(',')]
    rows.forEach(row => lines.push(row.map(cell).join(',')))
    const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${filename}.csv`
    // 部分浏览器要求节点在文档中才触发下载；立即回收 URL 也可能中断下载
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}
