<template>
  <div class="space-y-5 anim-fade-up">
    <div class="card">
      <div class="card-header">
        <div class="flex items-center gap-3">
          <div class="icon-box icon-blue">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 7v10c0 2.21 3.582 4 8 4s8-1.79 8-4V7M4 7c0 2.21 3.582 4 8 4s8-1.79 8-4M4 7c0-2.21 3.582-4 8-4s8 1.79 8 4m0 5c0 2.21-3.582 4-8 4s-8-1.79-8-4" />
            </svg>
          </div>
          <h2 class="text-base font-bold">数据源管理</h2>
        </div>
        <button @click="showModal = true; isEdit = false; resetForm()" class="btn btn-primary btn-sm">
          <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4" /></svg>
          新增
        </button>
      </div>
      <div class="table-wrap">
        <table class="table">
          <thead><tr><th style="width: 60px">ID</th><th>名称</th><th style="width: 80px">类型</th><th>主机</th><th style="width: 70px">端口</th><th>数据库</th><th style="width: 70px">状态</th><th style="width: 130px">操作</th></tr></thead>
          <tbody class="stagger">
            <tr v-for="ds in datasourceStore.datasources" :key="ds.id" class="group">
              <td class="table-cell-mono">{{ ds.id }}</td>
              <td class="table-cell-text font-medium">{{ ds.name }}</td>
              <td><span class="tag tag-teal">{{ ds.dbType }}</span></td>
              <td class="table-cell-mono">{{ ds.host }}</td>
              <td class="table-cell-mono">{{ ds.port }}</td>
              <td class="table-cell-mono">{{ ds.databaseName }}</td>
              <td>
                <span class="tag" :class="ds.status === 1 ? 'tag-green' : 'tag-red'">
                  <span class="dot" :class="ds.status === 1 ? 'dot-green' : 'dot-red'"></span>
                  {{ ds.status === 1 ? '正常' : '禁用' }}
                </span>
              </td>
              <td>
                <div class="flex gap-0.5 opacity-0 group-hover:opacity-100 transition-opacity">
                  <button @click="testConn(ds)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px]">测试</button>
                  <button @click="editDs(ds)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px]">编辑</button>
                  <button @click="deleteDs(ds)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px] !text-[var(--red)]">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!datasourceStore.datasources.length" class="py-16 text-center text-[var(--text-muted)] text-sm">暂无数据源</div>
      </div>
    </div>

    <transition name="page">
      <div v-if="showModal" class="modal-bg" @click.self="showModal = false">
        <div class="modal">
          <div class="modal-header"><h3 class="text-base font-bold">{{ isEdit ? '编辑数据源' : '新增数据源' }}</h3></div>
          <div class="modal-body space-y-3.5">
            <div><label>名称 *</label><input v-model="form.name" placeholder="数据源名称" /></div>
            <div><label>类型 *</label>
              <select v-model="form.dbType"><option value="MySQL">MySQL</option><option value="PostgreSQL">PostgreSQL</option><option value="Oracle">Oracle</option><option value="SQLServer">SQL Server</option></select>
            </div>
            <div class="grid grid-cols-3 gap-2.5">
              <div class="col-span-2"><label>主机 *</label><input v-model="form.host" placeholder="localhost" /></div>
              <div><label>端口 *</label><input v-model.number="form.port" type="number" placeholder="3306" /></div>
            </div>
            <div><label>数据库 *</label><input v-model="form.databaseName" placeholder="数据库名" /></div>
            <div class="grid grid-cols-2 gap-2.5">
              <div><label>用户名 *</label><input v-model="form.username" placeholder="root" /></div>
              <div><label>密码 *</label><input v-model="form.password" type="password" placeholder="密码" /></div>
            </div>
            <div><label>描述</label><textarea v-model="form.description" rows="2" placeholder="可选"></textarea></div>
          </div>
          <div class="modal-footer">
            <button @click="showModal = false" class="btn btn-secondary">取消</button>
            <button @click="handleSubmit" :disabled="submitting" class="btn btn-primary">
              <span v-if="submitting" class="spinner"></span>
              {{ submitting ? '保存中...' : '保存' }}
            </button>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useDatasourceStore } from '../stores/datasource'

const datasourceStore = useDatasourceStore()
const showModal = ref(false)
const isEdit = ref(false)
const editId = ref(null)
const submitting = ref(false)
const form = reactive({ name: '', dbType: 'MySQL', host: '', port: 3306, databaseName: '', username: '', password: '', description: '' })

const resetForm = () => Object.assign(form, { name: '', dbType: 'MySQL', host: '', port: 3306, databaseName: '', username: '', password: '', description: '' })
const editDs = (ds) => { isEdit.value = true; editId.value = ds.id; Object.assign(form, { name: ds.name, dbType: ds.dbType, host: ds.host, port: ds.port, databaseName: ds.databaseName, username: ds.username, password: '', description: ds.description }); showModal.value = true }
const deleteDs = async (ds) => { if (confirm(`确定删除 "${ds.name}"？`)) await datasourceStore.deleteDatasource(ds.id) }
const testConn = async (ds) => { alert(await datasourceStore.testConnection(ds.id) ? '连接成功！' : '连接失败！') }
const handleSubmit = async () => {
  if (!form.name || !form.host || !form.databaseName || !form.username || !form.password) { alert('请填写必填字段'); return }
  submitting.value = true
  try { isEdit.value ? await datasourceStore.updateDatasource(editId.value, form) : await datasourceStore.createDatasource(form); showModal.value = false; resetForm() } finally { submitting.value = false }
}

onMounted(() => datasourceStore.fetchDatasources())
</script>
