export default function Divider({ label }) {
  return (
    <div className="ui-divider">
      <span />
      {label && <strong>{label}</strong>}
      <span />
    </div>
  );
}
