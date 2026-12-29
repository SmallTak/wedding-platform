// 与工作台白框一致：百分比表示在可裁切距离上的偏移，缺一项时整对居中。
export function coverPosition({ coverFocusX: x, coverFocusY: y }) {
  return [x, y].every(value => Number.isFinite(value) && value >= 0 && value <= 1)
    ? `${x * 100}% ${y * 100}%`
    : 'center'
}
