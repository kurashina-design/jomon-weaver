package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import java.util.List;

@Entity
@lombok.Getter
public class Author {
    @Id
    private Long id;
    private String name;
    private String penName;
    private String internalNote;
    @OneToMany(fetch = FetchType.LAZY)
    private List<Book> books;
}
