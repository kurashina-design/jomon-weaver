package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class LibraryBranch {
    @Id
    private Long id;
    private String name;
}
