package example.library.domain;

import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class AbstractNamedRecord extends AbstractRecord {
    private String label;
}
