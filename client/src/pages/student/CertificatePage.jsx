import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { getStudentCertificate } from '../../services/studentService';

function gradeFor(score, totalMarks) {
  const percent = totalMarks > 0 ? (Number(score) / Number(totalMarks)) * 100 : 0;
  if (percent >= 90) return 'A+';
  if (percent >= 80) return 'A';
  if (percent >= 70) return 'B';
  if (percent >= 60) return 'C';
  return 'F';
}

function Ornament({ position }) {
  return (
    <div className={`cert-ornament cert-ornament-${position}`} aria-hidden="true">
      <span />
    </div>
  );
}

export default function CertificatePage() {
  const { attemptId } = useParams();
  const [searchParams] = useSearchParams();
  const [certificate, setCertificate] = useState(null);
  const [error, setError] = useState('');
  const printRequested = useRef(false);

  useEffect(() => {
    getStudentCertificate(attemptId)
      .then((data) => setCertificate(data.certificate))
      .catch((err) => setError(err.message || 'Certificate will be available once you pass this exam.'));
  }, [attemptId]);

  const grade = useMemo(
    () => certificate?.grade || gradeFor(certificate?.score, certificate?.totalMarks),
    [certificate]
  );

  useEffect(() => {
    if (certificate && searchParams.get('print') === '1' && !printRequested.current) {
      printRequested.current = true;
      window.setTimeout(() => window.print(), 300);
    }
  }, [certificate, searchParams]);

  if (error) {
    return (
      <div className="card-pad text-center">
        <p className="text-slate-700">Certificate will be available once you pass this exam.</p>
        <Link to={`/student/attempts/${attemptId}/result`} className="btn-secondary mt-4 inline-block">
          Back to result
        </Link>
      </div>
    );
  }

  if (!certificate) {
    return <div className="card-pad">Loading certificate...</div>;
  }

  const verifyUrl = `${window.location.origin}/verify/certificate/${certificate.certificateId}`;
  const subjectLine = certificate.subjectName
    ? `${certificate.examTitle} (${certificate.subjectName})`
    : certificate.examTitle;

  return (
    <div className="certificate-page">
      <div className="certificate-actions">
        <Link to={`/student/attempts/${attemptId}/result`} className="btn-secondary">
          Back to result
        </Link>
        <button type="button" onClick={() => window.print()} className="btn-primary">
          Download Certificate
        </button>
      </div>

      <article className="achievement-certificate" aria-label="Certificate of Achievement">
        <div className="certificate-inner-border" />
        <Ornament position="tl" />
        <Ornament position="tr" />
        <Ornament position="bl" />
        <Ornament position="br" />

        <div className="certificate-divider certificate-divider-top" />
        <div className="certificate-divider certificate-divider-bottom" />

        <header className="certificate-header">
          <p className="certificate-institution">ONLINE EXAMINATION SYSTEM</p>
          <h1>Certificate of Achievement</h1>
        </header>

        <section className="certificate-body">
          <p className="certificate-script">This is to certify that</p>
          <div className="certificate-student-name">{certificate.studentName}</div>
          <p className="certificate-script">has successfully completed the examination in</p>
          <p className="certificate-exam-title">{subjectLine}</p>
          <div className="certificate-score-pill">
            Score: {Number(certificate.score).toFixed(0)} / {certificate.totalMarks} <span>|</span> Grade: {grade}
          </div>
        </section>

        <section className="certificate-bottom">
          <div className="certificate-seal" aria-label="Official Seal">
            <div className="certificate-seal-ring">
              <span>★</span>
              <strong>SEAL</strong>
              <span>★</span>
            </div>
          </div>

          <div className="certificate-signature">
            <p>{certificate.authorizedBy}</p>
            <div />
            <span>Authorized Signatory</span>
          </div>

          <div className="certificate-signature">
            <p>{certificate.issueDate}</p>
            <div />
            <span>Date of Issue</span>
          </div>
        </section>

        <footer className="certificate-footer">
          Certificate ID: {certificate.certificateId} | Verify: {verifyUrl}
        </footer>
      </article>
    </div>
  );
}
