package example.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
@lombok.Getter
public class Book {
    @Id
    private Long id;
    private String title;
    private String genre;
    @Column(name = "author_id")
    private Long authorId;
    private String publishedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", insertable = false, updatable = false)
    private Author author;
    @ManyToOne(fetch = FetchType.LAZY)
    private Publisher publisher;
}
