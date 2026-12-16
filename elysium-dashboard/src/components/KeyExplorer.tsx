
import { useEffect, useState } from "react";
import {
  PieChart,
  Pie,
  Cell,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from "recharts";

import { fetchKeys } from "../services/monitoringService";
import type { KeyInfo } from "../types/monitoring";

const TYPE_COLORS: Record<string, string> = {
  STRING: "#8b5cf6",
  LIST: "#06b6d4",
  SET: "#22c55e",
  HASH: "#f59e0b",
  UNKNOWN: "#71717a",
};

function formatTTL(ttl: number): string {
  if (ttl === -2) return "Expired / Missing";
  if (ttl === -1) return "No expiration";
  return `${ttl}s`;
}

function formatValue(value: unknown): string {
  if (typeof value === "string") return value;
  return JSON.stringify(value, null, 2) ?? "null";
}

export default function KeyExplorer() {
  const [keys, setKeys] = useState<KeyInfo[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let isMounted = true;

    const loadKeys = async () => {
      try {
        const response = await fetchKeys();

        if (isMounted) {
          setKeys(response.keys);
          setError(null);
        }
      } catch (err) {
        if (isMounted) {
          setError(
            err instanceof Error
              ? err.message
              : "Failed to fetch keys"
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };

    loadKeys();

    const interval = window.setInterval(loadKeys, 2000);

    return () => {
      isMounted = false;
      window.clearInterval(interval);
    };
  }, []);

  // Calculate the number of keys belonging to each data type.
  const typeCounts = keys.reduce<Record<string, number>>(
    (counts, item) => {
      const type = item.type.toUpperCase();
      counts[type] = (counts[type] || 0) + 1;
      return counts;
    },
    {}
  );

  const typeDistribution = Object.entries(typeCounts).map(
    ([name, value]) => ({
      name,
      value,
      color: TYPE_COLORS[name] || TYPE_COLORS.UNKNOWN,
    })
  );

  return (
    <section className="key-explorer">
      <div className="key-explorer-header">
        <div>
          <h2>Key Explorer</h2>
          <p>Inspect keys currently stored in Elysium.</p>
        </div>

        <span className="key-count">
          {keys.length} Keys
        </span>
      </div>

      {/* Key Type Distribution */}
      <div className="type-distribution-card">
        <div className="type-distribution-header">
          <div>
            <h3>Key Type Distribution</h3>
            <p>Breakdown of stored keys by data structure</p>
          </div>
        </div>

        {typeDistribution.length === 0 ? (
          <div className="type-empty">
            No key type data available
          </div>
        ) : (
          <div className="type-chart-container">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={typeDistribution}
                  dataKey="value"
                  nameKey="name"
                  cx="50%"
                  cy="50%"
                  innerRadius={65}
                  outerRadius={100}
                  paddingAngle={4}
                >
                  {typeDistribution.map((item) => (
                    <Cell
                      key={item.name}
                      fill={item.color}
                    />
                  ))}
                </Pie>

                <Tooltip
                  contentStyle={{
                    background: "#18181b",
                    border: "1px solid #3f3f46",
                    borderRadius: "8px",
                    color: "#fff",
                  }}
                  formatter={(value) => [
                    value,
                    "Keys",
                  ]}
                />

                <Legend />
              </PieChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>

      {/* Key Table */}
      {loading && <p>Loading keys...</p>}

      {error && (
        <p className="key-error">{error}</p>
      )}

      {!loading && !error && keys.length === 0 && (
        <div className="key-empty">
          <h3>No keys found</h3>
          <p>Insert some data into Elysium to see it here.</p>
        </div>
      )}

      {!loading && !error && keys.length > 0 && (
        <div className="key-table-wrapper">
          <table className="key-table">
            <thead>
              <tr>
                <th>Key</th>
                <th>Type</th>
                <th>Value</th>
                <th>TTL</th>
              </tr>
            </thead>

            <tbody>
              {keys.map((item) => (
                <tr key={item.key}>
                  <td className="key-name">{item.key}</td>

                  <td>
                    <span className="key-type">
                      {item.type}
                    </span>
                  </td>

                  <td>
                    <pre className="key-value">
                      {formatValue(item.value)}
                    </pre>
                  </td>

                  <td>{formatTTL(item.ttl)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
