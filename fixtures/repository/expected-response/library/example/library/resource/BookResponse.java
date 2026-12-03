package example.library.resource;

import com.fasterxml.jackson.annotation.JsonInclude;
import example.library.domain.Author;
import example.library.domain.Book;
import example.library.domain.Publisher;
import example.library.resource.AuthorResponse;
import example.library.resource.PublisherResponse;
import jp.kurashina.commons.dto.ResponseField;
import jp.kurashina.commons.resource.AbstractEntityResponse;
import jp.kurashina.commons.util.BeanUtils;
import jp.kurashina.commons.util.CollectionUtils;
import jp.kurashina.commons.util.ResponseFieldUtils;
import jp.kurashina.commons.util.StringUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static example.library.domain.Book_.AUTHOR;
import static example.library.domain.Book_.GENRE;
import static example.library.domain.Book_.PUBLISHER;


@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class BookResponse extends AbstractEntityResponse {

    private static final Set<String> IGNORE_PROPERTY_SET = Set.of(AUTHOR, GENRE, PUBLISHER);

    public BookResponse() {};

    public BookResponse(Book book) {
        rawConstructor(book);
    }

    private void rawConstructor(Book book) {
        BeanUtils.copyProperties(book, this, IGNORE_PROPERTY_SET);
        if (StringUtils.isNotEmpty(book.getGenre())) {
            this.genre = Arrays.stream(book.getGenre().split(",")).map(String::trim).collect(Collectors.toList());
        }
    }

    public BookResponse(Book book, ResponseField responseField) {;
        if (ResponseFieldUtils.isEmpty(responseField)) {
            rawConstructor(book);
            return;
        }
        Set<String> rootFields = responseField.getRootFields();
        if (CollectionUtils.isNotEmpty(rootFields)) {
            rootFieldsConstructor(book, rootFields);
        }
        for (String nestedFieldKey : responseField.getNestedFieldKeySet()) {
            ResponseField nestedField = responseField.getNestedField(nestedFieldKey);
            switch (nestedFieldKey) {
                case AUTHOR:
                    Author author = book.getAuthor();
                    if (author != null) {
                        this.author = new AuthorResponse(author, nestedField);
                    }
                    break;
                case PUBLISHER:
                    Publisher publisher = book.getPublisher();
                    if (publisher != null) {
                        this.publisher = new PublisherResponse(publisher, nestedField);
                    }
                    break;
            }
        }
    }
    private void rootFieldsConstructor(Book book, Collection<String> rootFields) {
        if (rootFields.contains("ALL")) {
            rawConstructor(book);
        } else {
            BeanUtils.copySpecificProperties(book, this, rootFields, IGNORE_PROPERTY_SET);
            if (rootFields.contains(GENRE)) {
                if (StringUtils.isNotEmpty(book.getGenre())) {
            this.genre = Arrays.stream(book.getGenre().split(",")).map(String::trim).collect(Collectors.toList());
                }
            }
        }
        if (rootFields.contains(AUTHOR)) {
            Author author = book.getAuthor();
            if (author != null) {
                this.author = new AuthorResponse(author);
            }
        }
        if (rootFields.contains(PUBLISHER)) {
            Publisher publisher = book.getPublisher();
            if (publisher != null) {
                this.publisher = new PublisherResponse(publisher);
            }
        }
    }

    private Long id;

    private String title;

    private List<String> genre = new ArrayList<>();

    private Long authorId;

    private String publishedAt;

    private AuthorResponse author;

    private PublisherResponse publisher;

}
