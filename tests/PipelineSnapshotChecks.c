// Build with the Android NDK using the same includes and libs as libvulkan.so.
#include "../host/vulkan/vulkan_interpose.c"
#include <assert.h>
#include <unistd.h>
// Model a slow driver with no GPU. Keep the worker blocked until the calling
// thread has scheduled a second present. Shutdown must wait for it.
static _Atomic int reads, entered, release_read;
static VKAPI_ATTR VkResult VKAPI_CALL slow_read(VkDevice device, VkPipelineCache cache,
    size_t* size, void* data) {
    assert(device == g_device && cache == g_pipelineCache);
    if (!data) { *size = 4; return VK_SUCCESS; }
    assert(*size == 4);
    reads++;
    entered = 1;
    while (!release_read) usleep(1000);
    ((unsigned char*)data)[0]=42;
    ((unsigned char*)data)[1]=((unsigned char*)data)[2]=((unsigned char*)data)[3]=0;
    return VK_SUCCESS;
}

static VkResult merge_status;
static int merges;
static VKAPI_ATTR VkResult VKAPI_CALL fake_merge(VkDevice device, VkPipelineCache dst,
    uint32_t count, const VkPipelineCache* src) {
    assert(device == g_device && dst == g_pipelineCache && count == 1 && *src != dst);
    merges++;
    return merge_status;
}

static VKAPI_ATTR VkResult VKAPI_CALL fake_graphics(VkDevice device, VkPipelineCache cache,
    uint32_t count, const VkGraphicsPipelineCreateInfo* infos,
    const VkAllocationCallbacks* alloc, VkPipeline* out) {
    assert(device == g_device && cache == g_pipelineCache);
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL fake_compute(VkDevice device, VkPipelineCache cache,
    uint32_t count, const VkComputePipelineCreateInfo* infos,
    const VkAllocationCallbacks* alloc, VkPipeline* out) {
    assert(device == g_device && cache != VK_NULL_HANDLE);
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL invalid_size(VkDevice device, VkPipelineCache cache,
    size_t* size, void* data) {
    *size = data ? 5 : 4;
    return VK_SUCCESS;
}

static void update_checks(void) {
    char exact[sizeof "x/port17_vk_pipeline_cache.bin"];
    pc_build_path(exact, sizeof exact, "x");
    assert(!strcmp(exact, "x/port17_vk_pipeline_cache.bin"));
    pc_build_path(exact, sizeof exact, "xx");
    assert(!exact[0]);
    g_device = (VkDevice)(uintptr_t)1;
    g_pipelineCache = (VkPipelineCache)(uintptr_t)2;
    g_pipelineCacheEnabled = 1;
    real_CreateGraphicsPipelines = fake_graphics;
    real_CreateComputePipelines = fake_compute;
    pc_build_path(g_pipelineCachePath, sizeof g_pipelineCachePath, NULL);
    assert(hook_CreateGraphicsPipelines(g_device, VK_NULL_HANDLE, 1, NULL, NULL, NULL) == VK_SUCCESS);
    assert(!g_pipelineCacheDirty);
    for (int i = 0; i < 600; ++i) pipeline_cache_schedule();
    assert(!g_writerStarted);

    const char* path = "rg-pipeline-invalid-size.tmp";
    snprintf(g_pipelineCachePath, sizeof g_pipelineCachePath, "%s", path);
    VkPipelineCache local = (VkPipelineCache)(uintptr_t)3;
    assert(hook_CreateComputePipelines(g_device, local, 1, NULL, NULL, NULL) == VK_SUCCESS);
    assert(!g_pipelineCacheDirty);
    real_MergePipelineCaches = fake_merge;
    merge_status = VK_ERROR_OUT_OF_HOST_MEMORY;
    assert(hook_CreateComputePipelines(g_device, local, 1, NULL, NULL, NULL) == VK_SUCCESS);
    assert(!g_pipelineCacheDirty && merges == 1);
    merge_status = VK_SUCCESS;
    assert(hook_CreateComputePipelines(g_device, local, 1, NULL, NULL, NULL) == VK_SUCCESS);
    assert(g_pipelineCacheDirty && merges == 2);
    g_pipelineCacheDirty = 0;
    assert(hook_CreateGraphicsPipelines(g_device, VK_NULL_HANDLE, 1, NULL, NULL, NULL) == VK_SUCCESS);
    assert(g_pipelineCacheDirty && merges == 2);

    FILE* f = fopen(path, "wb");
    assert(f && fputc(42, f) == 42);
    fclose(f);
    real_GetPipelineCacheData = invalid_size;
    pipeline_snapshot(1);
    assert(g_pipelineCacheDirty);
    f = fopen(path, "rb");
    assert(f && fgetc(f) == 42 && fgetc(f) == EOF);
    fclose(f);
    remove(path);
    g_pipelineCacheDirtySinceMs = 0;
    real_MergePipelineCaches = NULL;
    printf("PASS memory-only cache, path bounds, graphics/compute updates, failed merge, invalid readback\n");
}

static void worker_checks(void) {
    // Run from a disposable writable directory.
    const char* file = "rg-pipeline-snapshot-test.tmp";
    g_device = (VkDevice)(uintptr_t)1;
    g_pipelineCache = (VkPipelineCache)(uintptr_t)2;
    g_pipelineCacheEnabled = g_pipelineCacheDirty = 1;
    real_GetPipelineCacheData = slow_read;
    snprintf(g_pipelineCachePath, sizeof g_pipelineCachePath, "%s", file);
    pthread_rwlock_wrlock(&g_pipelineCacheRwLock);
    pipeline_cache_schedule();
    pthread_mutex_lock(&g_pipelineIo);
    pipeline_join_locked();
    pthread_mutex_unlock(&g_pipelineIo);
    pthread_rwlock_unlock(&g_pipelineCacheRwLock);
    assert(!reads && g_pipelineCacheDirty && !g_writerBusy);
    g_pipelineCacheDirtySinceMs=0;
    pipeline_cache_schedule();
    for (int i=0;i<5000 && !entered;i++) usleep(1000);
    assert(entered && g_writerBusy);
    pipeline_cache_schedule();
    assert(reads==1);
    release_read=1;
    hook_DestroyDevice(g_device,NULL);
    assert(!g_writerBusy && !g_writerStarted && !g_pipelineCacheEnabled && !g_pipelineCacheDirty);
    assert(reads==1);
    FILE* f=fopen(file,"rb");
    assert(f);
    PipelineCacheFileHeader h;
    assert(fread(&h,sizeof h,1,f)==1 && h.dataSize==4);
    unsigned char data[4];
    assert(fread(data,1,sizeof data,f)==4 && data[0]==42);
    fclose(f);
    remove(file);
    printf("PASS contended cache, asynchronous driver read, coalescing and shutdown join\n");
}
int main(void) {
    assert(!pc_snapshot_due(0,3999,1000,0));
    assert(pc_snapshot_due(0,4000,1000,0));
    assert(!pc_snapshot_due(0,18999,5000,4000));
    assert(pc_snapshot_due(0,19000,5000,4000));
    assert(!pc_snapshot_due(0,19000,18000,4000));
    assert(pc_snapshot_due(1,19000,18000,18000));
    assert(pc_snapshot_due(1,0,123,123));
    unsigned old=0, current=0;
    uint64_t last=0, dirty=0;
    for (uint64_t t=1000; t<61000; t+=10) {
        if ((t-1000)%4000==0) dirty=t;
        if (t-dirty==3000) old++;
        if (dirty>last && pc_snapshot_due(0,t,dirty,last)) {current++;last=t;}
    }
    printf("PASS first, throttle, debounce, force; simulated 60s old=%u new=%u\n",old,current);
    assert(old==15 && current==4);
    update_checks();
    worker_checks();
    return 0;
}
