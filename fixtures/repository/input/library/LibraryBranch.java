package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalDate;

@Entity
public class LibraryBranch {
    @Id
    private Long id;
    private String name;
    private LocalDate openedOn;
}
