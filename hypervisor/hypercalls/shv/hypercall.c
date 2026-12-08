#define _GNU_SOURCE

#include "hypercall.h"

#include "memory.h"

#include <linux/kvm.h>
#include <sys/ioctl.h>
#include <sys/mman.h>
#include <sys/syscall.h>

#include <assert.h>
#include <err.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

/* Handle a system call from the guest app as a hypercall.
 *
 * Returns 1 if the guest should keep executing, 0 otherwise.
 */
int hypercall(struct kvm_regs *regs, uint8_t *memory, int vcpufd) {
  switch (HC_NUM) {
  case __NR_exit: // exit
    exit((int) ARG1);
  case __NR_exit_group: // exit_group
    printf("[HC] exit(%#llx)\n", ARG1);
    exit((int) ARG1);
  case __NR_arch_prctl: // arch_prctl
  case __NR_set_tid_address: // set_tid_address
    /* They are used by musl to set up threading: ignore. */
    fprintf(stderr, "ignored hypercall %lld\n", HC_NUM);
    break;
  case SYS_read:
    printf("read : fd=%lld buf=%llx count=%lld\n", ARG1, ARG2, ARG3);
    HC_RET = read((int) ARG1, memory + ARG2, (size_t) ARG3);
    break;
  case SYS_write:
    printf("write : fd=%lld buf=%llx count=%lld\n", ARG1, ARG2, ARG3);
    HC_RET = write((int) ARG1, memory + ARG2, (size_t) ARG3);
    break;
  case SYS_open:
    uint64_t guest_addr = ARG1;
    char* filename = (char*) (memory + guest_addr);
    int flags = (int) ARG2;
    mode_t mode = (mode_t) ARG3;
    printf("open : guest_addr=%llx filename=%s flags=%llx mode=%llx\n\n", ARG1, filename, ARG2, ARG3);

    if (flags & O_CREAT) {
      HC_RET = open(filename, flags, mode);
    } else {
      HC_RET = open(filename, flags);
    }
    printf("open(%s) returned %lld\n", filename, HC_RET);
    break;
  case SYS_close:
    printf("close : %lld\n\n", ARG1);
    HC_RET = close((int) ARG1);
    break;
  default:
    fprintf(stderr, "unsupported hypercall %lld\n", HC_NUM);
    break;
  }

  /* Update guest registers after hypercall operation. */
  ioctl(vcpufd, KVM_SET_REGS, regs);

  return 1;
}
