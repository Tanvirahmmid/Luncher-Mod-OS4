// SPDX-License-Identifier: AGPL-3.0-or-later
// Minimal ARM64 16-byte inline hooker for libkashidock.so.
#include <stdint.h>
#include <stddef.h>
#include <sys/mman.h>
#include <unistd.h>

static uint32_t *g_pool = NULL;
static size_t g_pool_used = 0;
static size_t g_pool_cap = 0;

static uint32_t *alloc_tramp(size_t max_words) {
    if (!g_pool || g_pool_used + max_words > g_pool_cap) {
        size_t ps = (size_t)sysconf(_SC_PAGESIZE);
        void *p = mmap(NULL, ps, PROT_READ | PROT_WRITE | PROT_EXEC, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
        if (p == MAP_FAILED) return NULL;
        g_pool = (uint32_t *)p;
        g_pool_used = 0;
        g_pool_cap = ps / 4;
    }
    uint32_t *out = g_pool + g_pool_used;
    g_pool_used += max_words;
    return out;
}

static void emit_jump(uint32_t **out, uint64_t dst) {
    uint32_t *p = *out;
    p[0] = 0x58000051u; // LDR X17, #8
    p[1] = 0xD61F0220u; // BR X17
    p[2] = (uint32_t)(dst & 0xFFFFFFFFu);
    p[3] = (uint32_t)(dst >> 32);
    *out = p + 4;
}

static void emit_mov64(uint32_t **out, uint32_t rd, uint64_t val) {
    uint32_t *p = *out;
    p[0] = 0xD2800000u | ((uint32_t)(val & 0xFFFFu) << 5) | rd;               // MOVZ Xd, #imm0
    p[1] = 0xF2A00000u | ((uint32_t)((val >> 16) & 0xFFFFu) << 5) | rd;       // MOVK Xd, #imm1, LSL #16
    p[2] = 0xF2C00000u | ((uint32_t)((val >> 32) & 0xFFFFu) << 5) | rd;       // MOVK Xd, #imm2, LSL #32
    p[3] = 0xF2E00000u | ((uint32_t)((val >> 48) & 0xFFFFu) << 5) | rd;       // MOVK Xd, #imm3, LSL #48
    *out = p + 4;
}

int kashi_arm64_hook(void *target, void *replace, void **orig) {
    if (!target || !replace || !orig) return -1;
    uint32_t *src = (uint32_t *)target;
    uint32_t *tramp = alloc_tramp(32);
    if (!tramp) return -1;
    uint32_t *w = tramp;

    for (int i = 0; i < 4; ++i) {
        uint32_t insn = src[i];
        uint64_t pc = (uint64_t)(uintptr_t)(src + i);

        // ADRP Xd, imm
        if ((insn & 0x9F000000u) == 0x90000000u) {
            uint32_t rd = insn & 0x1Fu;
            int64_t immlo = (insn >> 29) & 0x3;
            int64_t immhi = (insn >> 5) & 0x7FFFF;
            int64_t imm = (immhi << 2) | immlo;
            if (imm & (1LL << 20)) imm |= ~((1LL << 21) - 1);
            uint64_t addr = (pc & ~0xFFFULL) + (uint64_t)(imm << 12);
            emit_mov64(&w, rd, addr);
            continue;
        }
        // ADR Xd, imm
        if ((insn & 0x9F000000u) == 0x10000000u) {
            uint32_t rd = insn & 0x1Fu;
            int64_t immlo = (insn >> 29) & 0x3;
            int64_t immhi = (insn >> 5) & 0x7FFFF;
            int64_t imm = (immhi << 2) | immlo;
            if (imm & (1LL << 20)) imm |= ~((1LL << 21) - 1);
            uint64_t addr = pc + (uint64_t)imm;
            emit_mov64(&w, rd, addr);
            continue;
        }
        // Unconditional B imm26
        if ((insn & 0xFC000000u) == 0x14000000u) {
            int64_t imm = insn & 0x03FFFFFF;
            if (imm & (1LL << 25)) imm |= ~((1LL << 26) - 1);
            emit_jump(&w, pc + (uint64_t)(imm << 2));
            continue;
        }
        // Unconditional BL imm26 (only safe if not last insn, rare in prologue)
        if ((insn & 0xFC000000u) == 0x94000000u) {
            return -1;
        }
        // Reject conditional branches in the first 4 insns for safety
        if ((insn & 0x7E000000u) == 0x34000000u || (insn & 0xFF000010u) == 0x54000000u ||
            (insn & 0x7E000000u) == 0x36000000u) {
            return -1;
        }
        *w++ = insn;
    }

    emit_jump(&w, (uint64_t)(uintptr_t)(src + 4));
    __builtin___clear_cache((char *)tramp, (char *)w);

    size_t ps = (size_t)sysconf(_SC_PAGESIZE);
    uintptr_t page_start = (uintptr_t)src & ~(ps - 1);
    uintptr_t page_end = ((uintptr_t)(src + 4) + ps - 1) & ~(ps - 1);
    if (mprotect((void *)page_start, page_end - page_start, PROT_READ | PROT_WRITE | PROT_EXEC) != 0) {
        return -1;
    }
    uint32_t *patch = src;
    emit_jump(&patch, (uint64_t)(uintptr_t)replace);
    __builtin___clear_cache((char *)src, (char *)(src + 4));
    mprotect((void *)page_start, page_end - page_start, PROT_READ | PROT_EXEC);

    *orig = (void *)tramp;
    return 0;
}
