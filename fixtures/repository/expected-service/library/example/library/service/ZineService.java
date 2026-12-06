package example.library.service;

import example.library.resource.ZineResponse;
import example.library.support.Pagination;
import org.springframework.data.domain.Pageable;

import java.util.List;


public interface ZineService {

    Pagination<ZineResponse> pagination(Pageable pageable, String query, List<String> fieldList);

    Pagination<ZineResponse> paginationByTitle(Pageable pageable, String title, List<String> fieldList);

    Pagination<ZineResponse> paginationByIssue(Pageable pageable, Integer issue, List<String> fieldList);

    Pagination<ZineResponse> paginationByIssueAndTitle(Pageable pageable, Integer issue, String title, List<String> fieldList);

}
