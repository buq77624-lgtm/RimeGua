// Build like tests/PipelineSnapshotChecks.c. The driver callbacks below never touch a GPU.
#include "../host/vulkan/vulkan_interpose.c"
#include <assert.h>

typedef struct { VkDeviceMemory handle; VkDeviceSize offset; int mapped; } Expected;
static Expected expected[MAX_MEMORY];
static uint32_t tracked, next_id, flushes, invalidations, submits;
static int map_fails, allocation_fails;
static VkResult wait_result;

static VKAPI_ATTR VkResult VKAPI_CALL alloc_stub(VkDevice device,
    const VkMemoryAllocateInfo* info, const VkAllocationCallbacks* alloc, VkDeviceMemory* out)
{
    if (allocation_fails) return VK_ERROR_OUT_OF_DEVICE_MEMORY;
    *out = (VkDeviceMemory)(uintptr_t)++next_id;
    return VK_SUCCESS;
}

static VKAPI_ATTR void VKAPI_CALL free_stub(VkDevice d, VkDeviceMemory m, const VkAllocationCallbacks* a) {}
static VKAPI_ATTR void VKAPI_CALL unmap_stub(VkDevice d, VkDeviceMemory m) {}
static VKAPI_ATTR VkResult VKAPI_CALL map_stub(VkDevice device, VkDeviceMemory memory,
    VkDeviceSize offset, VkDeviceSize size, VkMemoryMapFlags flags, void** data)
{
    return map_fails ? VK_ERROR_MEMORY_MAP_FAILED : VK_SUCCESS;
}

static VkDeviceMemory allocate(uint32_t type)
{
    VkMemoryAllocateInfo info = { .sType = VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO,
        .allocationSize = 65536, .memoryTypeIndex = type };
    VkDeviceMemory h = VK_NULL_HANDLE;
    VkResult result = hook_AllocateMemory(g_device, &info, NULL, &h);
    assert(result == (allocation_fails ? VK_ERROR_OUT_OF_DEVICE_MEMORY : VK_SUCCESS));
    if (!allocation_fails && opt_flush && type == 1)
        expected[tracked++] = (Expected){ .handle = h };
    return h;
}

static void set_map(uint32_t i, VkDeviceSize offset)
{
    void* data = NULL;
    VkResult r = hook_MapMemory(g_device, expected[i].handle, offset, VK_WHOLE_SIZE, 0, &data);
    assert(r == (map_fails ? VK_ERROR_MEMORY_MAP_FAILED : VK_SUCCESS));
    if (r == VK_SUCCESS) {
        expected[i].mapped = 1;
        expected[i].offset = offset;
    }
}

static void unmap(uint32_t i)
{
    hook_UnmapMemory(g_device, expected[i].handle);
    expected[i].mapped = 0;
}

static void release(uint32_t i)
{
    hook_FreeMemory(g_device, expected[i].handle, NULL);
    expected[i] = expected[--tracked];
}

// Compare the ordered ranges to the original allocation-table scan, including its 256 limit.
static void check_ranges(VkDevice device, uint32_t n, const VkMappedMemoryRange* ranges)
{
    assert(device == g_device && n > 0 && n <= 256);
    assert(pthread_mutex_trylock(&g_memoryLock) == 0);
    pthread_mutex_unlock(&g_memoryLock);
    uint32_t at = 0;
    for (uint32_t i = 0; i < tracked && at < 256; ++i) {
        if (!expected[i].mapped) continue;
        assert(at < n);
        const VkMappedMemoryRange* r = &ranges[at++];
        assert(r->sType == VK_STRUCTURE_TYPE_MAPPED_MEMORY_RANGE && !r->pNext);
        assert(r->memory == expected[i].handle && r->offset == expected[i].offset);
        assert(r->size == VK_WHOLE_SIZE);
    }
    assert(at == n);
}

static VKAPI_ATTR VkResult VKAPI_CALL flush_stub(VkDevice d, uint32_t n, const VkMappedMemoryRange* ranges)
{
    check_ranges(d, n, ranges);
    ++flushes;
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL invalidate_stub(VkDevice d, uint32_t n, const VkMappedMemoryRange* ranges)
{
    check_ranges(d, n, ranges);
    ++invalidations;
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL submit_stub(VkQueue q, uint32_t n, const VkSubmitInfo* s, VkFence f)
{
    ++submits;
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL submit2_stub(VkQueue q, uint32_t n, const VkSubmitInfo2* s, VkFence f)
{
    ++submits;
    return VK_SUCCESS;
}

static VKAPI_ATTR VkResult VKAPI_CALL wait_stub(VkDevice d, uint32_t n, const VkFence* f, VkBool32 all, uint64_t timeout)
{
    return wait_result;
}

static void exercise(void)
{
    unsigned present = 0;
    for (uint32_t i = 0; i < tracked; ++i)
        if (expected[i].mapped) { present = 1; break; }
    unsigned f = flushes, inv = invalidations, s = submits;
    assert(hook_QueueSubmit(VK_NULL_HANDLE, 0, NULL, VK_NULL_HANDLE) == VK_SUCCESS);
    assert(flushes == f + present);
    assert(hook_QueueSubmit2(VK_NULL_HANDLE, 0, NULL, VK_NULL_HANDLE) == VK_SUCCESS);
    assert(flushes == f + 2 * present && submits == s + 2);
    wait_result = VK_TIMEOUT;
    assert(hook_WaitForFences(g_device, 0, NULL, 0, 0) == VK_TIMEOUT && inv == invalidations);
    wait_result = VK_SUCCESS;
    assert(hook_WaitForFences(g_device, 0, NULL, 0, 0) == VK_SUCCESS);
    assert(invalidations == inv + present);
}

int main(void)
{
    g_device = (VkDevice)(uintptr_t)1;
    real_AllocateMemory = alloc_stub;
    real_FreeMemory = free_stub;
    real_MapMemory = map_stub;
    real_UnmapMemory = unmap_stub;
    real_FlushMappedMemoryRanges = flush_stub;
    real_InvalidateMappedMemoryRanges = invalidate_stub;
    real_QueueSubmit = submit_stub;
    real_QueueSubmit2 = submit2_stub;
    real_WaitForFences = wait_stub;
    VkPhysicalDeviceMemoryProperties props = { .memoryTypeCount = 2 };
    props.memoryTypes[0].propertyFlags = VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
    props.memoryTypes[1].propertyFlags = VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT;
    fix_memory_properties(&props);
    assert(!opt_flush);
    exercise();
    props.memoryTypes[0].propertyFlags = VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT;
    props.memoryTypes[1].propertyFlags = VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT;
    fix_memory_properties(&props);
    assert(opt_flush);
    allocation_fails = 1;
    allocate(1);
    allocation_fails = 0;
    VkDeviceMemory other = allocate(0);
    hook_FreeMemory(g_device, other, NULL);
    assert(g_memoryCount == 0);

    for (int i = 0; i < 4; ++i) allocate(1);
    map_fails = 1;
    set_map(0, 0);
    map_fails = 0;
    exercise();
    set_map(3, 1024);
    set_map(2, 512);
    exercise();
    release(0); // Moving a mapped tail into an unmapped hole changes the order.
    exercise();
    unmap(0);
    exercise();
    set_map(0, 4096);
    exercise();
    release(0);
    exercise();
    while (tracked) release(tracked - 1);
    exercise();

    for (int i = 0; i < 257; i++) {
        allocate(1);
        set_map(i, 256);
        if (i >= 254) exercise();
    }
    unmap(0);
    exercise();
    while (tracked) release(tracked - 1);
    exercise();

    // The same driver handle can be reissued for an allocation without a mapping.
    VkDeviceMemory old = allocate(1);
    set_map(0, 512);
    exercise();
    release(0);
    --next_id;
    VkDeviceMemory reused = allocate(1);
    assert(reused == old);
    exercise();
    set_map(0, 8192);
    exercise();
    release(0);

    // A single live mapping at the end of the largest supported allocation table.
    while (tracked < MAX_MEMORY) allocate(1);
    set_map(tracked - 1, 256);
    exercise();
    exercise();
    release(0);
    exercise();
    unmap(0);
    exercise();
    while (tracked) release(0);

    uint32_t seed = 1014;
    for (int step = 0; step < 10000; ++step) {
        seed = 1664525u * seed + 1013904223u;
        uint32_t idx = tracked ? (seed >> 8) % tracked : 0;
        if (!tracked || (tracked < 512 && (seed >> 24) < 65)) allocate(1);
        else if ((seed >> 24) > 198) release(idx);
        else if (expected[idx].mapped) unmap(idx);
        else set_map(idx, (seed & 63) * 256);
        exercise();
    }
    while (tracked) release(0);
    exercise();
    assert(g_memoryCount == 0);
    printf("PASS 10000 allocation/map/removal steps, %u submits, %u flushes, %u invalidations\n",
           submits, flushes, invalidations);
    return 0;
}
