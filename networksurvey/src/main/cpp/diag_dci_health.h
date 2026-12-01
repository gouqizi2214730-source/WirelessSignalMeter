#ifndef DIAG_DCI_HEALTH_H
#define DIAG_DCI_HEALTH_H

#include <stdint.h>
#include <stddef.h>

/* Client ABI, not libdiag's internal ioctl request. reset_status is an INPUT
 * flag; leave it zero so a diagnostic query never clears vendor counters. */
struct diag_dci_health {
    uint32_t log_dropped, event_dropped, log_received, event_received;
    uint32_t reset_status;
};
_Static_assert(sizeof(struct diag_dci_health) == 20, "DCI health client ABI");
_Static_assert(offsetof(struct diag_dci_health, reset_status) == 16, "DCI health reset offset");

#endif
