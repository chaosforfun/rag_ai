<template>
  <div class="file-manager">
    <!-- 上传区域 -->
    <el-card class="upload-card">
      <template #header>
        <div class="card-header">
          <span>文件上传</span>
        </div>
      </template>
      
      <!-- Tab切换 -->
      <el-tabs v-model="activeTab" class="upload-tabs">
        <!-- 本地上传 -->
        <el-tab-pane label="本地文件" name="local">
          <el-upload
            class="upload-dragger"
            drag
            :auto-upload="false"
            :limit="10"
            :multiple="true"
            :on-change="handleFileChange"
            :file-list="fileList"
          >
            <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
            <div class="el-upload__text">
              将文件拖到此处，或<em>点击上传</em>
            </div>
            <template #tip>
              <div class="el-upload__tip">
                支持上传 markdown、office 文档（doc、docx、ppt、pptx、xls、xlsx）、图片文件
              </div>
            </template>
          </el-upload>
          
          <div class="upload-actions">
            <el-button type="primary" :loading="uploading" @click="handleUpload">
              开始上传
            </el-button>
            <el-button @click="clearFileList">清空列表</el-button>
          </div>
        </el-tab-pane>
        
        <!-- 网络链接 -->
        <el-tab-pane label="网络链接" name="url">
          <el-form :model="urlForm" label-width="80px">
            <el-form-item label="链接地址">
              <el-input
                v-model="urlForm.url"
                placeholder="请输入网页链接，例如：https://example.com/doc"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="urlUploading" @click="handleUrlUpload">
                提取内容
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
    
    <!-- 文件列表 -->
    <el-card class="file-list-card">
      <template #header>
        <div class="card-header flex-between">
          <span>文件列表</span>
          <div class="filter-actions">
            <el-select v-model="filterType" placeholder="文件类型" @change="handleFilterChange">
              <el-option label="全部" value="" />
              <el-option label="Markdown" value="markdown" />
              <el-option label="Office文档" value="office" />
              <el-option label="图片" value="image" />
              <el-option label="网络链接" value="url" />
            </el-select>
            <el-button type="primary" @click="loadFileList">
              <el-icon><Refresh /></el-icon>
              刷新
            </el-button>
          </div>
        </div>
      </template>
      
      <el-table :data="fileTableData" v-loading="loading" stripe>
        <el-table-column prop="name" label="文件名" min-width="200">
          <template #default="{ row }">
            <div class="file-name-cell">
              <el-icon :size="20" :color="getFileIconColor(row.type)">
                <component :is="getFileIcon(row.type)" />
              </el-icon>
              <span>{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="type" label="类型" width="120">
          <template #default="{ row }">
            <el-tag :type="getFileTagType(row.type)">{{ getFileTypeName(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="size" label="大小" width="120">
          <template #default="{ row }">
            {{ formatFileSize(row.size) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.status)">{{ getStatusName(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="uploadTime" label="上传时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.uploadTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handlePreview(row)">预览</el-button>
            <el-button 
              v-if="row.status === 'failed'" 
              link 
              type="warning" 
              @click="handleReprocess(row)"
            >
              重新处理
            </el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      
      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadFileList"
          @current-change="loadFileList"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox, UploadFile, UploadFiles } from 'element-plus'
import {
  UploadFilled,
  Refresh,
  Document,
  Picture,
  Link
} from '@element-plus/icons-vue'
import {
  uploadFile,
  uploadUrl,
  getFileList,
  deleteFile,
  reprocessFile,
  FileType,
  FileInfo
} from '@/api/file'

// 活动Tab
const activeTab = ref('local')

// 文件上传相关
const fileList = ref<UploadFile[]>([])
const uploading = ref(false)
const urlUploading = ref(false)
const urlForm = reactive({
  url: ''
})

// 文件列表相关
const loading = ref(false)
const filterType = ref('')
const fileTableData = ref<FileInfo[]>([])
const pagination = reactive({
  page: 1,
  size: 10,
  total: 0
})

// 文件变化处理
const handleFileChange = (_file: UploadFile, files: UploadFiles) => {
  fileList.value = files
}

// 清空文件列表
const clearFileList = () => {
  fileList.value = []
}

// 获取文件类型
const getFileType = (fileName: string): FileType => {
  const ext = fileName.toLowerCase().split('.').pop() || ''
  const imageExts = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg']
  const officeExts = ['doc', 'docx', 'ppt', 'pptx', 'xls', 'xlsx', 'pdf']
  const mdExts = ['md', 'markdown']
  
  if (imageExts.includes(ext)) return FileType.IMAGE
  if (officeExts.includes(ext)) return FileType.OFFICE
  if (mdExts.includes(ext)) return FileType.MARKDOWN
  
  return FileType.OFFICE
}

// 上传文件
const handleUpload = async () => {
  if (fileList.value.length === 0) {
    ElMessage.warning('请先选择要上传的文件')
    return
  }
  
  uploading.value = true
  
  try {
    for (const uploadFileItem of fileList.value) {
      if (uploadFileItem.raw) {
        const fileType = getFileType(uploadFileItem.name)
        await uploadFile(uploadFileItem.raw, fileType)
      }
    }
    
    ElMessage.success('文件上传成功')
    clearFileList()
    loadFileList()
  } catch (error) {
    console.error('上传失败:', error)
  } finally {
    uploading.value = false
  }
}

// 上传网络链接
const handleUrlUpload = async () => {
  if (!urlForm.url.trim()) {
    ElMessage.warning('请输入链接地址')
    return
  }
  
  urlUploading.value = true
  
  try {
    await uploadUrl(urlForm.url)
    ElMessage.success('链接内容提取成功')
    urlForm.url = ''
    loadFileList()
  } catch (error) {
    console.error('上传失败:', error)
  } finally {
    urlUploading.value = false
  }
}

// 加载文件列表
const loadFileList = async () => {
  loading.value = true
  
  try {
    const params: { page: number; size: number; type?: FileType } = {
      page: pagination.page,
      size: pagination.size
    }
    
    if (filterType.value) {
      params.type = filterType.value as FileType
    }
    
    const result = await getFileList(params)
    fileTableData.value = result.list
    pagination.total = result.total
  } catch (error) {
    console.error('加载文件列表失败:', error)
  } finally {
    loading.value = false
  }
}

// 过滤条件变化
const handleFilterChange = () => {
  pagination.page = 1
  loadFileList()
}

// 获取文件图标
const getFileIcon = (type: FileType) => {
  switch (type) {
    case FileType.IMAGE:
      return Picture
    case FileType.URL:
      return Link
    default:
      return Document
  }
}

// 获取文件图标颜色
const getFileIconColor = (type: FileType) => {
  switch (type) {
    case FileType.IMAGE:
      return '#67c23a'
    case FileType.URL:
      return '#409eff'
    case FileType.MARKDOWN:
      return '#e6a23c'
    default:
      return '#909399'
  }
}

// 获取文件Tag类型
const getFileTagType = (type: FileType) => {
  switch (type) {
    case FileType.IMAGE:
      return 'success'
    case FileType.URL:
      return 'primary'
    case FileType.MARKDOWN:
      return 'warning'
    default:
      return 'info'
  }
}

// 获取文件类型名称
const getFileTypeName = (type: FileType) => {
  switch (type) {
    case FileType.MARKDOWN:
      return 'Markdown'
    case FileType.OFFICE:
      return 'Office文档'
    case FileType.IMAGE:
      return '图片'
    case FileType.URL:
      return '网络链接'
    default:
      return '未知'
  }
}

// 获取状态Tag类型
const getStatusTagType = (status: string) => {
  switch (status) {
    case 'processing':
      return 'primary'
    case 'completed':
      return 'success'
    case 'failed':
      return 'danger'
    default:
      return 'info'
  }
}

// 获取状态名称
const getStatusName = (status: string) => {
  switch (status) {
    case 'processing':
      return '处理中'
    case 'completed':
      return '已完成'
    case 'failed':
      return '处理失败'
    default:
      return '未知'
  }
}

// 格式化文件大小
const formatFileSize = (bytes: number): string => {
  if (bytes === 0) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i]
}

// 格式化时间
const formatTime = (time: string): string => {
  return new Date(time).toLocaleString('zh-CN')
}

// 预览文件
const handlePreview = (row: FileInfo) => {
  if (row.url) {
    window.open(row.url, '_blank')
  } else if (row.filePath) {
    ElMessage.info('文件预览功能开发中')
  }
}

// 重新处理文件
const handleReprocess = async (row: FileInfo) => {
  try {
    await reprocessFile(row.id)
    ElMessage.success('已开始重新处理')
    loadFileList()
  } catch (error) {
    console.error('重新处理失败:', error)
  }
}

// 删除文件
const handleDelete = (row: FileInfo) => {
  ElMessageBox.confirm(`确定要删除文件 "${row.name}" 吗？`, '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await deleteFile(row.id)
      ElMessage.success('删除成功')
      loadFileList()
    } catch (error) {
      console.error('删除失败:', error)
    }
  }).catch(() => {})
}

// 页面加载时获取文件列表
onMounted(() => {
  loadFileList()
})
</script>

<style scoped>
.file-manager {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.upload-card,
.file-list-card {
  border-radius: 8px;
}

.card-header {
  display: flex;
  align-items: center;
}

.filter-actions {
  display: flex;
  gap: 12px;
}

.upload-tabs {
  margin-top: 16px;
}

.upload-dragger :deep(.el-upload-dragger) {
  width: 100%;
}

.upload-actions {
  margin-top: 16px;
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.file-name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pagination-container {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}
</style>
