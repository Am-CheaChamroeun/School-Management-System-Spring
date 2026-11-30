package school_management_system.com.school_management_system.common.response;

import java.util.Comparator;
import java.util.function.Function;

/** A fixed order for lists that are returned whole, so two requests agree. */
public final class ListOrder {

    private ListOrder() {
    }

    /** Sorts by the first key, then by the second to break ties. Missing values go last. */
    public static <T, A extends Comparable<? super A>, B extends Comparable<? super B>> Comparator<T> by(
            Function<T, A> first, Function<T, B> second) {
        return Comparator.<T, A>comparing(first, Comparator.nullsLast(Comparator.<A>naturalOrder()))
                .thenComparing(second, Comparator.nullsLast(Comparator.<B>naturalOrder()));
    }
}
