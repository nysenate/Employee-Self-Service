package gov.nysenate.ess.travel.provider.miles;

import gov.nysenate.ess.core.dao.base.BaseRowMapper;
import gov.nysenate.ess.core.dao.base.BasicSqlQuery;
import gov.nysenate.ess.core.dao.base.DbVendor;
import gov.nysenate.ess.core.dao.base.SqlBaseDao;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Reads the IRS business mileage rates stored in {@code travel.irs_mileage_rate}.
 * ESS never writes this table; new rates are added by hand with a migration.
 */
@Repository
public class IrsMileageRateDao extends SqlBaseDao {

    public MileageRate getMileageRate(LocalDate startDate) {
        MapSqlParameterSource params = new MapSqlParameterSource("date", toDate(startDate));
        String sql = SqlIrsRateQuery.GET_MILEAGE_RATE.getSql(schemaMap());
        IrsMileageRateDao.MileageRateMapper mapper = new MileageRateMapper();
        List<MileageRate> mileageRateList = localNamedJdbc.query(sql, params, mapper);
        if (mileageRateList.isEmpty()) {
            throw new IncorrectResultSizeDataAccessException(0);
        }
        else {
            return mileageRateList.get(0);
        }
    }

    /**
     * @return the stored rate with the latest start date, or empty if no rates are stored.
     */
    public Optional<MileageRate> getNewestMileageRate() {
        String sql = SqlIrsRateQuery.GET_NEWEST_MILEAGE_RATE.getSql(schemaMap());
        return localNamedJdbc.query(sql, new MileageRateMapper()).stream().findFirst();
    }

    private enum SqlIrsRateQuery implements BasicSqlQuery {

        GET_MILEAGE_RATE(
                "SELECT m.start_date, m.end_date, m.rate \n " +
                        "FROM ${travelSchema}.irs_mileage_rate m \n " +
                        "WHERE :date BETWEEN m.start_date and m.end_date"
        ),
        GET_NEWEST_MILEAGE_RATE(
                "SELECT m.start_date, m.end_date, m.rate \n" +
                        "FROM ${travelSchema}.irs_mileage_rate m \n" +
                        "ORDER BY m.start_date DESC, m.end_date DESC \n" +
                        "LIMIT 1"
        );

        SqlIrsRateQuery(String sql) {
            this.sql = sql;
        }

        private final String sql;

        @Override
        public String getSql() {
            return this.sql;
        }

        @Override
        public DbVendor getVendor() {
            return DbVendor.POSTGRES;
        }
    }

    private static class MileageRateMapper extends BaseRowMapper<MileageRate> {
        @Override
        public MileageRate mapRow(ResultSet resultSet, int i) throws SQLException {
            return new MileageRate(
                    resultSet.getDate("start_date").toLocalDate(),
                    resultSet.getDate("end_date").toLocalDate(),
                    resultSet.getString("rate").replace("$", ""));
        }
    }
}
