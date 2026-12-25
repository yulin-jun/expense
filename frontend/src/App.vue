<template>
  <router-view v-slot="{ Component, route }">
    <transition name="fade-slide" mode="out-in">
      <component :is="Component" :key="route.path" />
    </transition>
  </router-view>
</template>

<script setup>
// 根组件仅承载路由出口，布局与鉴权逻辑分别在 layouts / router 中实现
</script>
