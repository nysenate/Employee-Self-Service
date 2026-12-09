package gov.nysenate.ess.travel.request.attachment;

import com.google.common.collect.ImmutableMap;
import gov.nysenate.ess.core.BaseTest;
import gov.nysenate.ess.core.annotation.IntegrationTest;
import gov.nysenate.ess.core.config.DatabaseConfig;
import gov.nysenate.ess.core.dao.base.SqlQueryUtils;
import jakarta.annotation.Resource;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

@Category(IntegrationTest.class)
@Transactional(value = DatabaseConfig.localTxManager)
public class SqlAttachmentDaoIT extends BaseTest {
    private static final int UPLOADER_ID = 999999931;

    @Autowired private SqlAttachmentDao attachmentDao;
    @Resource(name = "localNamedJdbcTemplate") private NamedParameterJdbcTemplate jdbc;
    @Resource(name = "schemaMap") private ImmutableMap<String, String> schemaMap;

    @Test
    public void ownersAreTheUploaderAndEveryApplicationTheFileIsOn() {
        Attachment attachment = upload();
        int firstApp = insertApplication();
        int secondApp = insertApplication();
        attachmentDao.saveTravelAppAttachments(List.of(attachment), firstApp);
        attachmentDao.saveTravelAppAttachments(List.of(attachment), secondApp);

        AttachmentOwners owners = attachmentDao.selectOwners(attachment.getAttachmentId());

        assertEquals(Integer.valueOf(UPLOADER_ID), owners.uploaderEmpId());
        assertEquals(Set.of(firstApp, secondApp), Set.copyOf(owners.appIds()));
    }

    @Test
    public void fileOnNoApplicationIsOwnedOnlyByItsUploader() {
        Attachment attachment = upload();

        assertEquals(new AttachmentOwners(UPLOADER_ID, List.of()),
                attachmentDao.selectOwners(attachment.getAttachmentId()));
    }

    @Test
    public void unknownFileHasNoOwners() {
        assertEquals(new AttachmentOwners(null, List.of()), attachmentDao.selectOwners(UUID.randomUUID()));
    }

    private Attachment upload() {
        Attachment attachment = new Attachment(UUID.randomUUID(), "receipt.pdf", "application/pdf");
        attachmentDao.saveAttachment(attachment, UPLOADER_ID);
        return attachment;
    }

    private int insertApplication() {
        String sql = SqlQueryUtils.substituteSchema(schemaMap, """
                INSERT INTO ${travelSchema}.app(traveler_id, submitted_by_id, status)
                VALUES (:empId, :empId, 'APPROVED')
                RETURNING app_id""");
        return jdbc.queryForObject(sql, new MapSqlParameterSource("empId", UPLOADER_ID), Integer.class);
    }
}
