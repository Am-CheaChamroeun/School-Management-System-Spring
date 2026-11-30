package school_management_system.com.school_management_system.room;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private String name;
    private int capacity;

    /** Weekly lessons name rooms as free text, so the comparison ignores case and outer spaces. */
    public boolean hasName(String other) {
        return other != null && name.trim().equalsIgnoreCase(other.trim());
    }
}
