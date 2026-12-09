import React from "react";
import Hero from "app/components/Hero";
import Card from "app/components/Card";
import { isoToLongDate } from "app/utils/dateUtils";
import { Link } from "react-router-dom";

export default function KnowBe4Assignment({ assignment }) {
  return (
    <>
      <Hero>{assignment.task.title}</Hero>
      <Card className="mt-5 pb-5">
        {assignment.completed ? (
          <Card.Header>
            Records indicate you completed this cybersecurity training on or
            before {isoToLongDate(assignment.timestamp)}
          </Card.Header>
        ) : (
          <Card.Header>
            Please follow the instructions below to complete your training.
          </Card.Header>
        )}

        <div className="m-5 mb-8">
          <Link to="/myinfo/personnel/tasks/assignments">
            Return to Personnel To-Do List
          </Link>
        </div>

        {!assignment.completed && (
          <div className="m-auto w-3/4">
            <h2 className="my-2 text-2xl">Training Instructions</h2>
            <p>
              <span className="font-semibold">
                All employees are required to complete online cybersecurity
                awareness training within the calendar year. New employees have
                30 days to complete, existing employees will be notified of
                their completion deadline.
              </span>
              <br />
              Assignment emails will be sent to employees&apos; Senate
              mailboxes.
              <br />
              Follow the email instructions or visit the link below to complete
              the course. If you need assistance, please contact the STS
              Helpline at 518-455-2313.
            </p>
            <div className="mt-2">
              <a
                href={assignment.task.url}
                target="_blank"
                rel="noopener noreferrer"
              >
                Cybersecurity Training Course
              </a>
            </div>
          </div>
        )}
      </Card>
    </>
  );
}
