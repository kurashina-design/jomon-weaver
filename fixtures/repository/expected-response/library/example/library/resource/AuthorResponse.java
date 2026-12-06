package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.Author;
import example.library.domain.Book;
import example.library.support.AbstractEntityResponse;
import example.library.support.BeanUtils;
import example.library.support.CollectionUtils;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import static example.library.domain.Author_.BOOKS;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class AuthorResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of(BOOKS);

    public AuthorResponse() {};

    public AuthorResponse(Author author) {
        rawConstructor(author);
    }

    private void rawConstructor(Author author) {
        BeanUtils.copyProperties(author, this, IGNORE_PROPERTY_SET);
    }

    public AuthorResponse(Author author, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(author);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(author, rootFields);
        }
        for (String nestedFieldKey : responseField.getNestedFieldKeySet()) {
            ResponseField nestedField = responseField.getNestedField(nestedFieldKey);
            switch (nestedFieldKey) {
                case BOOKS:
                    List<Book> books = author.getBooks();
                    if (CollectionUtils.isNotEmpty(books)) {
                        this.books = new ArrayList<>();
                        for (Book book : books) {
                            this.books.add(new BookResponse(book, nestedField));
                        }
                    }
                    break;
            }
        }
    }
    private void rootFieldsConstructor(Author author, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(author);
        } else {
            BeanUtils.copySpecificProperties(author, this, rootFields, IGNORE_PROPERTY_SET);
        }
        if (rootFields.contains(BOOKS)) {
            List<Book> books = author.getBooks();
            if (CollectionUtils.isNotEmpty(books)) {
                this.books = new ArrayList<>();
                for (Book book : books) {
                    this.books.add(new BookResponse(book));
                }
            }
        }
    }

    private Long id;

    private String name;

    private String penName;

    private String internalNote;

    private List<BookResponse> books;

}
