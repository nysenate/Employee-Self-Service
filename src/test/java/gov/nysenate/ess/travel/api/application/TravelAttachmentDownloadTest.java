package gov.nysenate.ess.travel.api.application;

import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.travel.department.Department;
import gov.nysenate.ess.travel.employee.TravelEmployee;
import gov.nysenate.ess.travel.request.app.TravelApplication;
import gov.nysenate.ess.travel.request.app.TravelApplicationService;
import gov.nysenate.ess.travel.request.attachment.Attachment;
import gov.nysenate.ess.travel.request.attachment.AttachmentOwners;
import gov.nysenate.ess.travel.request.attachment.SqlAttachmentDao;
import gov.nysenate.ess.travel.utils.AttachmentService;
import org.apache.shiro.authz.AuthorizationException;
import org.apache.shiro.authz.Permission;
import org.apache.shiro.subject.Subject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.junit.rules.TemporaryFolder;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Category(UnitTest.class)
public class TravelAttachmentDownloadTest {
    private static final UUID ATTACHMENT_ID = EditDraftFixture.ATTACHMENT_ID;
    private static final int UPLOADER_ID = 600;
    private static final int UPLOADERS_APP_ID = 412;
    private static final byte[] CONTENT = "receipt".getBytes(StandardCharsets.UTF_8);

    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private final TravelApplicationService appService = mock(TravelApplicationService.class);
    private final AttachmentService attachmentService = mock(AttachmentService.class);
    private final SqlAttachmentDao attachmentDao = mock(SqlAttachmentDao.class);
    private final Subject subject = mock(Subject.class);
    private int callerId;
    private final TravelApplicationCtrl controller = new TravelApplicationCtrl() {
        @Override protected Subject getSubject() { return subject; }
        @Override protected int getSubjectEmployeeId() { return callerId; }
    };

    @Before
    public void setUp() throws Exception {
        ReflectionTestUtils.setField(controller, "appService", appService);
        ReflectionTestUtils.setField(controller, "attachmentService", attachmentService);
        ReflectionTestUtils.setField(controller, "attachmentDao", attachmentDao);
        File file = folder.newFile();
        Files.write(file.toPath(), CONTENT);
        when(attachmentService.getAttachmentFile(ATTACHMENT_ID.toString())).thenReturn(file);
        when(attachmentDao.selectAttachment(ATTACHMENT_ID.toString()))
                .thenReturn(new Attachment(ATTACHMENT_ID, "receipt.pdf", "application/pdf"));
        when(appService.getTravelApplication(EditDraftFixture.APP_ID)).thenReturn(EditDraftFixture.application());
        when(appService.getTravelApplication(UPLOADERS_APP_ID)).thenReturn(uploadersApplication());
    }

    @Test
    public void uploaderGetsFileThatIsOnNoApplication() throws Exception {
        callAsEmployeeWithoutTravelRoles(UPLOADER_ID);
        when(attachmentDao.selectOwners(ATTACHMENT_ID)).thenReturn(new AttachmentOwners(UPLOADER_ID, List.of()));

        ResponseEntity<byte[]> response = download(ATTACHMENT_ID);

        assertArrayEquals(CONTENT, response.getBody());
        assertEquals(MediaType.APPLICATION_PDF, response.getHeaders().getContentType());
    }

    @Test
    public void employeeWhoMayViewAnyApplicationWithTheFileGetsIt() throws Exception {
        callAsEmployeeWithoutTravelRoles(EditDraftFixture.TRAVELER_ID);
        when(attachmentDao.selectOwners(ATTACHMENT_ID))
                .thenReturn(new AttachmentOwners(null, List.of(UPLOADERS_APP_ID, EditDraftFixture.APP_ID)));

        assertArrayEquals(CONTENT, download(ATTACHMENT_ID).getBody());
    }

    @Test
    public void employeeWhoNeitherUploadedNorMayViewItsApplicationsIsRefused() {
        callAsEmployeeWithoutTravelRoles(999);
        when(attachmentDao.selectOwners(ATTACHMENT_ID))
                .thenReturn(new AttachmentOwners(UPLOADER_ID, List.of(UPLOADERS_APP_ID, EditDraftFixture.APP_ID)));

        assertThrows(AuthorizationException.class, () -> download(ATTACHMENT_ID));
    }

    @Test
    public void unknownAttachmentIsRefused() {
        UUID unknown = UUID.fromString("5f0c3a8e-1d2b-4c6e-9a7f-0b1c2d3e4f50");
        callAsEmployeeWithoutTravelRoles(UPLOADER_ID);
        when(attachmentDao.selectOwners(unknown)).thenReturn(new AttachmentOwners(null, List.of()));
        when(attachmentDao.selectAttachment(unknown.toString())).thenThrow(new EmptyResultDataAccessException(1));

        assertThrows(AuthorizationException.class, () -> download(unknown));
    }

    private ResponseEntity<byte[]> download(UUID attachmentId) throws Exception {
        return controller.getAttachment(attachmentId);
    }

    private void callAsEmployeeWithoutTravelRoles(int employeeId) {
        callerId = employeeId;
        when(subject.isPermitted(any(Permission.class))).thenAnswer(invocation ->
                invocation.<Permission>getArgument(0).toString().contains(String.valueOf(employeeId)));
    }

    private static TravelApplication uploadersApplication() {
        TravelEmployee traveler = new TravelEmployee(EditDraftFixture.employee(UPLOADER_ID),
                new Department(EditDraftFixture.employee(700), Set.of()));
        return new TravelApplication.Builder(traveler, 700)
                .withAppId(UPLOADERS_APP_ID)
                .withCreatedBy(EditDraftFixture.employee(UPLOADER_ID))
                .build();
    }
}
