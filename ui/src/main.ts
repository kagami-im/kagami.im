import { createApp } from 'vue'
import { createPinia } from 'pinia'

import './styles/tokens.css'
import './style.css'
import App from './App.vue'
import { router } from './router'
import { useAuthStore } from './stores/auth'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia).use(router).mount('#app')

// Restore the session asynchronously so first paint is never blocked.
useAuthStore(pinia).restore()
