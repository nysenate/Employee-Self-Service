import React from "react";
import { ThemeContext, themes } from "app/ThemeContext";
import Navigation from "app/components/Navigation";
import AppLayout from "app/components/AppLayout";
import RequirePermission from "app/components/RequirePermission";
import LoadingStatus from "app/components/LoadingStatus";
import useCheckPermission from "app/hooks/useCheckPermission";
import { travelPermissions } from "./shared/travelPermissions";
import { Navigate, Route, Routes, useParams } from "react-router-dom";
import NotFound from "app/views/NotFound";
import ApplicationHistory from "app/views/travel/application/history";
import SubmitApplication from "app/views/travel/application/submit";
import Drafts from "app/views/travel/application/drafts";
import ReviewHistory from "app/views/travel/reviewer/history";
import ReviewQueue from "app/views/travel/reviewer/queue/ReviewQueuePage";
import { AsyncBadge } from "app/components/Badge";
import { useReviewQueue } from "app/views/travel/reviewer/queue/useReviewQueue";
import ResubmitTravelApplicationPage from "app/views/travel/application/resubmit";
import {
  historyDetailsUrl,
  parseApplicationId,
} from "app/views/travel/application/workflow/applicationRoutes";

import EditTravelApplication from "./application/edit/EditTravelApplication";

export default function TravelRouter() {
  return (
    <ThemeContext.Provider value={themes.travel}>
      <Routes>
        <Route path="" element={<TravelLayout />}>
          <Route
            path="/applications/new"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <SubmitApplication />
              </RequirePermission>
            }
          />
          <Route
            path="/applications/new/:draftId"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <SubmitApplication />
              </RequirePermission>
            }
          />
          <Route
            path="/applications/drafts"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <Drafts />
              </RequirePermission>
            }
          />
          <Route
            path="/applications"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <ApplicationHistory />
              </RequirePermission>
            }
          />
          <Route
            path="/applications/:appId/edit"
            element={
              <RequirePermission permission={travelPermissions.edit}>
                <EditTravelApplication />
              </RequirePermission>
            }
          />
          <Route
            path="/applications/:appId/resubmit"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <ResubmitTravelApplicationPage />
              </RequirePermission>
            }
          />

          <Route
            path="/application/:appId"
            element={
              <RequirePermission permission={travelPermissions.submit}>
                <ApplicationNotificationRedirect />
              </RequirePermission>
            }
          />

          <Route
            path="/manage/review-history"
            element={
              <RequirePermission permission={travelPermissions.reviewHistory}>
                <ReviewHistory />
              </RequirePermission>
            }
          />
          <Route
            path="/manage/queue"
            element={
              <RequirePermission permission={travelPermissions.review}>
                <ReviewQueue />
              </RequirePermission>
            }
          />
          <Route
            path="/manage/review"
            element={
              <RequirePermission permission={travelPermissions.review}>
                <Navigate to="/travel/manage/queue" replace />
              </RequirePermission>
            }
          />

          <Route path="" element={<TravelLanding />} />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </ThemeContext.Provider>
  );
}

// Senators cannot submit applications, so send them to the queue they review.
function TravelLanding() {
  const submit = useCheckPermission(travelPermissions.submit);
  const review = useCheckPermission(travelPermissions.review);

  if (submit.isChecking || (!submit.isAllowed && review.isChecking)) {
    return (
      <LoadingStatus
        message="Checking access…"
        layout="centered"
        size="lg"
        className="min-h-48 p-6"
      />
    );
  }

  const landing =
    !submit.isAllowed && review.isAllowed ? "manage/queue" : "applications";
  return <Navigate to={landing} replace />;
}

function ApplicationNotificationRedirect() {
  const { appId: routeAppId } = useParams();
  const appId = parseApplicationId(routeAppId);

  if (appId === null) {
    return <NotFound />;
  }

  return <Navigate to={historyDetailsUrl(appId)} replace />;
}

function TravelLayout() {
  return (
    <AppLayout>
      <Navigation>
        <Navigation.Title>Travel Menu</Navigation.Title>
        <Navigation.Section
          name="My Travel"
          permission={travelPermissions.submit}
        >
          <Navigation.Link to="/travel/applications/new">
            Submit Travel Application
          </Navigation.Link>
          <Navigation.Link to="/travel/applications" end>
            Travel History
          </Navigation.Link>
          <Navigation.Link to="/travel/applications/drafts">
            Drafts
          </Navigation.Link>
        </Navigation.Section>
        <Navigation.Section
          name="Manage Travel"
          permission={travelPermissions.manage}
        >
          <Navigation.Link
            to="/travel/manage/queue"
            permission={travelPermissions.review}
          >
            <span className="mr-auto">Review Travel</span>
            <AsyncBadge
              useData={useReviewQueue}
              selectCount={countPendingReviews}
              hideWhenZero
              title="Travel applications awaiting review"
            />
          </Navigation.Link>
          <Navigation.Link
            to="/travel/manage/review-history"
            permission={travelPermissions.reviewHistory}
          >
            Review History
          </Navigation.Link>
        </Navigation.Section>
      </Navigation>
    </AppLayout>
  );
}

function countPendingReviews(reviewQueue) {
  return Object.values(reviewQueue).reduce(
    (count, roleQueue) => count + roleQueue.length,
    0,
  );
}
