package gov.nysenate.ess.core.service.pec.external.knowbe4.assignment;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

public class KnowBe4Pagination {

    @JsonProperty("perPage")
    @JsonAlias("per_page")
    private Integer perPage;

    @JsonProperty("nextCursor")
    @JsonAlias("next_cursor")
    private String nextCursor;

    public KnowBe4Pagination() {}

    public Integer getPerPage() {
        return perPage;
    }

    public void setPerPage(Integer perPage) {
        this.perPage = perPage;
    }

    public String getNextCursor() {
        return nextCursor;
    }

    public void setNextCursor(String nextCursor) {
        this.nextCursor = nextCursor;
    }
}
