package school_management_system.com.school_management_system.invoice;

import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

/** Who may look at one invoice and its money records. */
public final class InvoiceAccessPolicy {

    private InvoiceAccessPolicy() {
    }

    public static void assertCanView(CurrentUserProvider currentUser, Invoice invoice) {
        if (currentUser.isStudent() && !invoice.getStudent().getId().equals(currentUser.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own invoices");
        }
        if (currentUser.isParent() && !currentUser.getOwnStudentIds().contains(invoice.getStudent().getId())) {
            throw new AccessDeniedException("Parents can only access their own children's invoices");
        }
    }
}
