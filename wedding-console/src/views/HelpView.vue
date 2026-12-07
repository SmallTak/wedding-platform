<script setup>
import { ref } from 'vue'
import {
  ImagePlus,
  Layers,
  MessageSquareText,
  Coins,
  Eye,
  Play,
} from '@lucide/vue'

const base = import.meta.env.BASE_URL

const videos = ref([
  {
    id: 'collection',
    episode: '第一集',
    title: '作品集管理',
    subtitle: '新建 · 传图 · 送审 · 审核 · 发布',
    icon: ImagePlus,
    color: '#4f7c6e',
    src: `${base}videos/01-zuopinji-guanli.mp4`,
    desc: '从新建作品集开始：上传图片、设封面、提交审核，管理员在审核中心通过后发布上线。',
  },
  {
    id: 'photos',
    episode: '第二集',
    title: '图片管理与妆前妆后对比标记',
    subtitle: '上传 · 排序 · 封面 · 对比标记',
    icon: Layers,
    color: '#8e6b3e',
    src: `${base}videos/02-tupian-guanli-duibi-biaoji.mp4`,
    desc: '图片上传、拖动排序、设封面，以及妆前妆后对比标记：选组号、点妆前/妆后、保存后官网和小程序详情页出现对比滑杆。',
  },
  {
    id: 'feedback',
    episode: '第三集',
    title: '客户评价',
    subtitle: '审核 · 回复 · 代提交',
    icon: MessageSquareText,
    color: '#6e6a4f',
    src: `${base}videos/03-kehu-pingjia.mp4`,
    desc: '评价先审核再公开，及时回复客户；需要代提交时选已发布的作品集，创作者系统自动带出。',
  },
  {
    id: 'points',
    episode: '第四集',
    title: '糖诗甄选与积分下发',
    subtitle: '商品上下架 · 下发凭证',
    icon: Coins,
    color: '#7a4a5c',
    src: `${base}videos/04-jifen-shangpin-xiafa.mp4`,
    desc: '商品按金额定价、上下架。下发积分在客户账号里操作，必须上传凭证。客人到店用积分换东西时，在同一处做线下扣减，不建积分商品。流水在积分记录里可查。',
  },
  {
    id: 'homepage',
    episode: '第五集',
    title: '首页运营配置',
    subtitle: '作品轮播 · 精选评价',
    icon: Eye,
    color: '#4a6a8e',
    src: `${base}videos/05-shouye-yunying.mp4`,
    desc: '配置官网首页的作品轮播和精选评价：选好内容、排好顺序、发布后去官网核对。',
  },
])

const activeVideo = ref('collection')

/**
 * 切换当前播放的操作指引视频。
 * @param {string} id 视频标识
 */
function selectVideo(id) {
  activeVideo.value = id
}
</script>

<template>
  <main class="dashboard-content help-content">
    <!-- Episode Picker -->
    <nav class="help-module-bar" aria-label="培训视频">
      <button
        v-for="video in videos"
        :key="video.id"
        type="button"
        :class="['help-module-chip', { active: activeVideo === video.id }]"
        :style="{ '--chip-color': video.color }"
        @click="selectVideo(video.id)"
      >
        <component :is="video.icon" :size="18" />
        <span>{{ video.episode }} · {{ video.title }}</span>
      </button>
    </nav>

    <!-- Active Video -->
    <section
      v-for="video in videos"
      v-show="activeVideo === video.id"
      :key="video.id"
      class="help-module-detail"
    >
      <header class="help-module-header" :style="{ borderColor: video.color }">
        <component :is="video.icon" :size="32" :style="{ color: video.color }" />
        <div>
          <h2>{{ video.episode }} · {{ video.title }}</h2>
          <p>{{ video.subtitle }}</p>
        </div>
      </header>

      <div class="help-video-wrap">
        <video
          class="help-video"
          :src="video.src"
          controls
          preload="metadata"
          playsinline
        ></video>
        <p class="help-video-desc">
          <Play :size="16" />
          <span>{{ video.desc }}</span>
        </p>
      </div>
    </section>
  </main>
</template>

<style scoped>
.help-video-wrap {
  max-width: 1100px;
  margin: 0 auto;
}

.help-video {
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 14px;
  background: #101613;
  box-shadow: 0 12px 32px rgba(16, 22, 19, 0.18);
}

.help-video-desc {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 16px;
  color: var(--text-secondary, #5a6a60);
  font-size: 15px;
  line-height: 1.7;
}

.help-video-desc svg {
  flex: none;
  margin-top: 4px;
}
</style>
