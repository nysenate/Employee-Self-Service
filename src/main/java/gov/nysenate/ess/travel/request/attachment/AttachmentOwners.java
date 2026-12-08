package gov.nysenate.ess.travel.request.attachment;

import java.util.List;

/**
 * @param uploaderEmpId null for files uploaded before uploaders were recorded.
 */
public record AttachmentOwners(Integer uploaderEmpId, List<Integer> appIds) {

    public boolean isUploadedBy(int empId) {
        return uploaderEmpId != null && uploaderEmpId == empId;
    }
}
