package example.library.service;

import example.library.domain.Publisher;
import example.library.repository.PublisherRepository;
import example.library.resource.PublisherResponse;
import example.library.support.CollectionUtils;
import example.library.support.PaginationHelper;
import example.library.support.ResponseField;
import example.library.support.ResponseFieldUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;


@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class PublisherServiceImpl implements PublisherService {

    private final PublisherRepository publisherRepository;
    private final PaginationHelper<Publisher, PublisherResponse> paginationHelper = new PaginationHelper<>();

    @Override
    @Transactional(readOnly = true)
    public Publisher findByCountryAndName(String country, String name) {
        return publisherRepository.findByCountryAndName(country, name);
    }

    @Override
    @Transactional(readOnly = true)
    public PublisherResponse findByCountryAndName(String country, String name, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Publisher publisher = publisherRepository.findByCountryAndName(country, name);
        if (publisher != null) {
            return new PublisherResponse(publisher, responseField);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Publisher findByName(String name) {
        return publisherRepository.findByName(name);
    }

    @Override
    @Transactional(readOnly = true)
    public PublisherResponse findByName(String name, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Publisher publisher = publisherRepository.findByName(name);
        if (publisher != null) {
            return new PublisherResponse(publisher, responseField);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Publisher findById(Long id) {
        return publisherRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public PublisherResponse findById(Long id, List<String> fieldList) {
        ResponseField responseField = ResponseFieldUtils.build(fieldList);
        Publisher publisher = publisherRepository.findById(id).orElse(null);
        if (publisher != null) {
            return new PublisherResponse(publisher, responseField);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Publisher> findByNameAndRetiredAtIsNull(String name) {
        return publisherRepository.findByNameAndRetiredAtIsNull(name);
    }

    @Override
    @Transactional(readOnly = true)
    public Publisher findByCountryNotAndRetiredAtIsNotNull(String country) {
        return publisherRepository.findByCountryNotAndRetiredAtIsNotNull(country);
    }

    private List<PublisherResponse> getPublisherResponseList(Collection<Publisher> publisherCollection, ResponseField responseField) {
        List<PublisherResponse> publisherResponseList = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(publisherCollection)) {
            publisherCollection.forEach(publisher -> publisherResponseList.add(new PublisherResponse(publisher, responseField)));
        }
        return publisherResponseList;
    }

}
