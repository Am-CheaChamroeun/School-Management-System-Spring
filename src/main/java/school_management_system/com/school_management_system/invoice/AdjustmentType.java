package school_management_system.com.school_management_system.invoice;

public enum AdjustmentType {
    CHARGE,
    DISCOUNT,
    SCHOLARSHIP,
    CREDIT;

    /** Charges raise what is owed; everything else lowers it. */
    public boolean increasesAmountDue() {
        return this == CHARGE;
    }
}
