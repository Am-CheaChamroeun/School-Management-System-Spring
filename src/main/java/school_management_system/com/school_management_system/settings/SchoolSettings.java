package school_management_system.com.school_management_system.settings;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "school_settings")
public class SchoolSettings {

    @Id
    private Integer id = 1;


    private String schoolName = "School";
    private String address;
    private String phoneNumber;
    private String email;
    private String currency = "USD";
    private String documentFooter;
}
