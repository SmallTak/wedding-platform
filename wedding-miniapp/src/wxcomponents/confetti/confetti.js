// components/confetti/confetti.js
// 礼花彩纸组件：canvas 2d 实现，零依赖
// 页面里放 <confetti id="fx" />，再调 selectComponent('#fx').celebrate()

// 粉色生日配色（糖诗粉 + 一点金）
var COLORS = ['#f06292', '#f48fb1', '#f8bbd0', '#e75480', '#ffb3c6', '#ffd166', '#ffffff']
var SHAPES = ['rect', 'circle', 'ribbon', 'star']
var GRAVITY = 0.12    // 重力：越大掉得越快
var DRAG = 0.99       // 空气阻力
var MAX_FALL = 3.2    // 最大下落速度，纸片飘落感的关键

function rand(min, max) { return min + Math.random() * (max - min) }
function pick(arr) { return arr[Math.floor(Math.random() * arr.length)] }

Component({
  lifetimes: {
    detached: function () { this.stopLoop() }
  },

  methods: {
    // 首次发射时初始化 canvas 节点
    ensureCanvas: function () {
      var self = this
      if (this._ready) return Promise.resolve()
      if (this._initing) return this._initing
      this._initing = new Promise(function (resolve) {
        self.createSelectorQuery()
          .select('#confettiCanvas')
          .fields({ node: true, size: true })
          .exec(function (res) {
            if (!res || !res[0] || !res[0].node || !res[0].width || !res[0].height) {
              self._initing = null
              resolve()
              return
            }
            var canvas = res[0].node
            var dpr = (wx.getWindowInfo && wx.getWindowInfo().pixelRatio) || 2
            canvas.width = res[0].width * dpr
            canvas.height = res[0].height * dpr
            var ctx = canvas.getContext('2d')
            ctx.scale(dpr, dpr)
            self._canvas = canvas
            self._ctx = ctx
            self._W = res[0].width
            self._H = res[0].height
            self._parts = []
            self._ready = true
            resolve()
          })
      })
      return this._initing
    },

    makeParticle: function (x, y, vx, vy) {
      return {
        x: x, y: y, vx: vx, vy: vy,
        size: rand(6, 12),
        color: pick(COLORS),
        shape: pick(SHAPES),
        rot: rand(0, Math.PI * 2),      // 平面旋转角
        vr: rand(-0.15, 0.15),          // 旋转速度
        flip: rand(0, Math.PI * 2),     // 翻面相位（用 cos 压扁模拟翻面）
        vf: rand(0.05, 0.14),           // 翻面速度
        sway: rand(0.6, 1.8),           // 摇摆频率
        phase: rand(0, Math.PI * 2),    // 摇摆相位
        life: 1,
        decay: rand(0.0015, 0.0035)     // 淡出速度
      }
    },

    // 双侧礼炮：从底部两角斜向上喷
    cannon: function (count) {
      var self = this
      count = count || 70
      return this.ensureCanvas().then(function () {
        if (!self._ready) return
        for (var i = 0; i < count; i++) {
          self._parts.push(self.makeParticle(8, self._H - 6, rand(2.5, 7.5), -rand(10.5, 16.5)))
          self._parts.push(self.makeParticle(self._W - 8, self._H - 6, -rand(2.5, 7.5), -rand(10.5, 16.5)))
        }
        self.startLoop()
      })
    },

    // 顶部飘落：从画面上方缓缓落下
    rain: function (count) {
      var self = this
      count = count || 60
      return this.ensureCanvas().then(function () {
        if (!self._ready) return
        for (var i = 0; i < count; i++) {
          self._parts.push(self.makeParticle(rand(0, self._W), rand(-self._H * 0.35, -10), rand(-0.5, 0.5), rand(0.4, 1.4)))
        }
        self.startLoop()
      })
    },

    // 中心绽放：在指定位置向四周炸开（默认画面上方 1/3 处）
    burst: function (count, cx, cy) {
      var self = this
      count = count || 60
      return this.ensureCanvas().then(function () {
        if (!self._ready) return
        cx = (cx == null ? self._W / 2 : cx)
        cy = (cy == null ? self._H * 0.32 : cy)
        for (var i = 0; i < count; i++) {
          var a = rand(0, Math.PI * 2)
          var sp = rand(2, 8)
          self._parts.push(self.makeParticle(cx, cy, Math.cos(a) * sp, Math.sin(a) * sp - 2))
        }
        self.startLoop()
      })
    },

    // 生日全套：双侧礼炮 + 中心绽放 + 顶部飘落
    celebrate: function () {
      var self = this
      this.cannon(70)
      setTimeout(function () { self.burst(60) }, 180)
      setTimeout(function () { self.rain(50) }, 380)
    },

    startLoop: function () {
      if (this._running) return
      this._running = true
      var self = this
      var frame = function (t) {
        self.step(t || 0)
        if (self._parts.length) {
          self._rafId = self._canvas.requestAnimationFrame(frame)
        } else {
          self._running = false
          self._ctx.clearRect(0, 0, self._W, self._H)
        }
      }
      this._rafId = this._canvas.requestAnimationFrame(frame)
    },

    stopLoop: function () {
      if (this._canvas && this._rafId) this._canvas.cancelAnimationFrame(this._rafId)
      this._running = false
      this._parts = []
    },

    step: function (t) {
      var ctx = this._ctx
      var W = this._W, H = this._H
      ctx.clearRect(0, 0, W, H)
      var alive = []
      for (var i = 0; i < this._parts.length; i++) {
        var p = this._parts[i]
        // 物理：重力 + 阻力，下落速度封顶并缓缓逼近（飘落感）
        p.vy += GRAVITY
        if (p.vy > MAX_FALL) p.vy += (MAX_FALL - p.vy) * 0.12
        p.vx *= DRAG
        p.vy *= 0.995
        // 摇摆：横向叠加一个正弦漂移
        p.x += p.vx + Math.sin(t / 700 * p.sway + p.phase) * 0.7
        p.y += p.vy
        p.rot += p.vr
        p.flip += p.vf
        // 快落地时加速淡出
        p.life -= (p.y > H * 0.72 ? p.decay * 3 : p.decay)
        if (p.y > H + 24 || p.life <= 0) continue
        alive.push(p)
        this.drawParticle(p)
      }
      this._parts = alive
    },

    drawParticle: function (p) {
      var ctx = this._ctx
      var s = p.size
      ctx.save()
      ctx.translate(p.x, p.y)
      ctx.rotate(p.rot)
      ctx.scale(1, Math.cos(p.flip))   // 压扁 = 翻面
      ctx.globalAlpha = Math.max(p.life, 0)
      ctx.fillStyle = p.color
      if (p.shape === 'rect') {
        ctx.fillRect(-s / 2, -s * 0.32, s, s * 0.64)
      } else if (p.shape === 'circle') {
        ctx.beginPath()
        ctx.arc(0, 0, s * 0.36, 0, Math.PI * 2)
        ctx.fill()
      } else if (p.shape === 'star') {
        ctx.beginPath()
        for (var i = 0; i < 10; i++) {
          var r = (i % 2 === 0 ? s * 0.62 : s * 0.28)
          var a = -Math.PI / 2 + i * Math.PI / 5
          if (i === 0) ctx.moveTo(Math.cos(a) * r, Math.sin(a) * r)
          else ctx.lineTo(Math.cos(a) * r, Math.sin(a) * r)
        }
        ctx.closePath()
        ctx.fill()
      } else {
        // ribbon 丝带：两条贝塞尔夹出一条波浪带
        ctx.beginPath()
        ctx.moveTo(-s, -s * 0.14)
        ctx.quadraticCurveTo(-s * 0.4, -s * 0.5, 0, 0)
        ctx.quadraticCurveTo(s * 0.4, s * 0.5, s, s * 0.14)
        ctx.lineTo(s, s * 0.34)
        ctx.quadraticCurveTo(s * 0.4, s * 0.7, 0, s * 0.2)
        ctx.quadraticCurveTo(-s * 0.4, -s * 0.3, -s, s * 0.06)
        ctx.closePath()
        ctx.fill()
      }
      ctx.restore()
    }
  }
})
