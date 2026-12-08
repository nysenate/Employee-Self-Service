package gov.nysenate.ess.travel.request.app;

import com.google.common.eventbus.EventBus;
import gov.nysenate.ess.core.annotation.UnitTest;
import gov.nysenate.ess.core.model.personnel.Employee;
import gov.nysenate.ess.travel.authorization.role.TravelRole;
import gov.nysenate.ess.travel.department.Department;
import gov.nysenate.ess.travel.employee.TravelEmployee;
import gov.nysenate.ess.travel.request.attachment.Attachment;
import gov.nysenate.ess.travel.request.attachment.AttachmentOwners;
import gov.nysenate.ess.travel.request.attachment.SqlAttachmentDao;
import gov.nysenate.ess.travel.request.draft.Draft;
import gov.nysenate.ess.travel.review.ApplicationReview;
import gov.nysenate.ess.travel.review.ApplicationReviewService;
import gov.nysenate.ess.travel.review.policy.ReviewPolicyRegistry;
import gov.nysenate.ess.travel.review.policy.ReviewPolicyType;
import org.apache.shiro.authz.AuthorizationException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Category(UnitTest.class)
public class TravelAppAttachmentOwnershipTest {
    private static final int APP_ID = 411;
    private static final int USER_ID = 101;
    private static final int OTHER_ID = 600;
    private static final UUID OWN_UPLOAD = UUID.fromString("0b6f1c2e-6a51-4d1f-9a43-1c7e2f9d0001");
    private static final UUID OTHERS_UPLOAD = UUID.fromString("0b6f1c2e-6a51-4d1f-9a43-1c7e2f9d0002");
    private static final UUID ON_APPLICATION = UUID.fromString("0b6f1c2e-6a51-4d1f-9a43-1c7e2f9d0003");

    private final TravelApplicationService applications = mock(TravelApplicationService.class);
    private final ApplicationReviewService reviews = mock(ApplicationReviewService.class);
    private final SqlAttachmentDao attachments = mock(SqlAttachmentDao.class);
    private final EventBus events = mock(EventBus.class);
    private final TravelAppUpdateService service = new TravelAppUpdateService();
    private final Employee user = employee(USER_ID);

    public TravelAppAttachmentOwnershipTest() {
        ReflectionTestUtils.setField(service, "travelApplicationService", applications);
        ReflectionTestUtils.setField(service, "appReviewService", reviews);
        ReflectionTestUtils.setField(service, "eventBus", events);
        ReflectionTestUtils.setField(service, "attachmentDao", attachments);
        when(reviews.createApplicationReview(any())).thenAnswer(invocation -> new ApplicationReview(
                invocation.getArgument(0), new ReviewPolicyRegistry().resolve(ReviewPolicyType.STANDARD, 1)));
        when(attachments.selectOwners(OWN_UPLOAD)).thenReturn(new AttachmentOwners(USER_ID, List.of()));
        when(attachments.selectOwners(OTHERS_UPLOAD)).thenReturn(new AttachmentOwners(OTHER_ID, List.of()));
    }

    @Before
    public void beginSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @After
    public void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    public void submitNamingSomeoneElsesUploadIsRefusedAndSavesNothing() {
        Draft draft = draftWith(OTHERS_UPLOAD);

        assertThrows(AuthorizationException.class, () -> service.submitTravelApplication(draft, user));
        verify(applications, never()).saveApplication(any());
        verify(reviews, never()).saveApplicationReview(any());
    }

    @Test
    public void submitWithOwnUploadIsSaved() {
        Draft draft = draftWith(OWN_UPLOAD);

        service.submitTravelApplication(draft, user);

        verify(applications).saveApplication(draft.getTravelApplication());
    }

    @Test
    public void editKeepingAFileWithNoRecordedUploaderIsSaved() {
        when(attachments.selectOwners(ON_APPLICATION)).thenReturn(new AttachmentOwners(null, List.of(APP_ID)));
        TravelApplication original = storedApplication(AppStatus.APPROVED);
        when(applications.getTravelApplication(APP_ID)).thenReturn(original);

        service.editTravelApp(APP_ID, proposedWith(ON_APPLICATION), user);

        verify(applications).saveApplication(original);
        assertEquals(List.of(ON_APPLICATION), attachmentIds(original));
    }

    @Test
    public void editAddingSomeoneElsesUploadIsRefusedAndSavesNothing() {
        when(attachments.selectOwners(ON_APPLICATION)).thenReturn(new AttachmentOwners(null, List.of(APP_ID)));
        when(applications.getTravelApplication(APP_ID)).thenReturn(storedApplication(AppStatus.APPROVED));

        assertThrows(AuthorizationException.class,
                () -> service.editTravelApp(APP_ID, proposedWith(ON_APPLICATION, OTHERS_UPLOAD), user));
        verify(applications, never()).saveApplication(any());
    }

    @Test
    public void resubmitKeepingSomeoneElsesFileAndAddingOwnUploadIsSaved() {
        when(attachments.selectOwners(ON_APPLICATION)).thenReturn(new AttachmentOwners(OTHER_ID, List.of(APP_ID)));
        TravelApplication original = storedApplication(AppStatus.DISAPPROVED);
        when(reviews.getApplicationReviewByAppId(APP_ID)).thenReturn(rejectedReview(original));

        service.resubmitApp(APP_ID, proposedWith(ON_APPLICATION, OWN_UPLOAD), user);

        verify(applications).saveApplication(original);
        assertEquals(List.of(ON_APPLICATION, OWN_UPLOAD), attachmentIds(original));
    }

    @Test
    public void resubmitAddingSomeoneElsesUploadIsRefusedAndSavesNothing() {
        when(attachments.selectOwners(ON_APPLICATION)).thenReturn(new AttachmentOwners(OTHER_ID, List.of(APP_ID)));
        TravelApplication original = storedApplication(AppStatus.DISAPPROVED);
        when(reviews.getApplicationReviewByAppId(APP_ID)).thenReturn(rejectedReview(original));

        assertThrows(AuthorizationException.class,
                () -> service.resubmitApp(APP_ID, proposedWith(ON_APPLICATION, OTHERS_UPLOAD), user));
        verify(applications, never()).saveApplication(any());
        verify(reviews, never()).saveApplicationReview(any());
    }

    private Draft draftWith(UUID... attachmentIds) {
        Draft draft = new Draft(USER_ID, traveler());
        draft.getTravelApplication().setAttachments(attachments(attachmentIds));
        return draft;
    }

    private static TravelApplication storedApplication(AppStatus status) {
        return new TravelApplication.Builder(traveler(), 700)
                .withAppId(APP_ID)
                .withCreatedBy(employee(USER_ID))
                .withStatus(new TravelApplicationStatus(status))
                .withAttachments(attachments(ON_APPLICATION))
                .build();
    }

    private static TravelApplication proposedWith(UUID... attachmentIds) {
        return new TravelApplication.Builder(traveler(), 700)
                .withAttachments(attachments(attachmentIds))
                .build();
    }

    private static ApplicationReview rejectedReview(TravelApplication original) {
        return new ApplicationReview(77, original,
                new ReviewPolicyRegistry().resolve(ReviewPolicyType.STANDARD, 1),
                TravelRole.NONE, List.of(), false);
    }

    private static List<Attachment> attachments(UUID... ids) {
        return Arrays.stream(ids)
                .map(id -> new Attachment(id, "receipt.pdf", "application/pdf"))
                .toList();
    }

    private static List<UUID> attachmentIds(TravelApplication app) {
        return app.getAttachments().stream().map(Attachment::getAttachmentId).toList();
    }

    private static TravelEmployee traveler() {
        return new TravelEmployee(employee(OTHER_ID), new Department(employee(700), Set.of()));
    }

    private static Employee employee(int id) {
        Employee employee = new Employee();
        employee.setEmployeeId(id);
        return employee;
    }
}
