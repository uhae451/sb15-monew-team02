import { format, parseISO } from "date-fns";
import type { InterestTrendItem } from "@/api/interests/types";
import { TREND_COLORS } from "@/features/interests/lib/trendColors";

interface InterestTrendChartProps {
  dates: string[];
  interests: InterestTrendItem[];
}

const WIDTH = 720;
const HEIGHT = 340;
const PADDING = { top: 48, right: 24, bottom: 40, left: 56 };
const PLOT_WIDTH = WIDTH - PADDING.left - PADDING.right;
const PLOT_HEIGHT = HEIGHT - PADDING.top - PADDING.bottom;

/* Y축 눈금: 최댓값을 4칸 안팎으로 나누는 보기 좋은 간격(1·2·5 × 10^n)
   구독자 수는 정수이므로 간격은 최소 1명 (최댓값이 4명 이하면 0~4 고정) */
function buildYTicks(maxValue: number): number[] {
  if (maxValue <= 4) return [0, 1, 2, 3, 4];
  const rough = maxValue / 4;
  const magnitude = 10 ** Math.floor(Math.log10(rough));
  const step =
    [1, 2, 5, 10].map((m) => m * magnitude).find((s) => s >= rough) ??
    10 * magnitude;
  const top = Math.ceil(maxValue / step) * step;
  const ticks: number[] = [];
  for (let value = 0; value <= top; value += step) ticks.push(value);
  return ticks;
}

/* 관심사 트렌드 꺾은선 차트 (추정값 구간은 점선, 추정값 점은 속이 빈 원) */
export default function InterestTrendChart({
  dates,
  interests,
}: InterestTrendChartProps) {
  const maxValue = Math.max(
    0,
    ...interests.flatMap((item) => item.points.map((p) => p.subscriberCount)),
  );
  const yTicks = buildYTicks(maxValue);
  const yMax = yTicks[yTicks.length - 1];

  const x = (index: number) =>
    PADDING.left +
    (dates.length <= 1
      ? PLOT_WIDTH / 2
      : (PLOT_WIDTH * index) / (dates.length - 1));
  const y = (value: number) =>
    PADDING.top + PLOT_HEIGHT - (PLOT_HEIGHT * value) / yMax;

  return (
    <svg
      viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
      className="w-full h-auto"
      role="img"
      aria-label="관심사별 구독자 수 추이"
    >
      <text
        x={PADDING.left - 40}
        y={PADDING.top - 24}
        className="fill-gray-400 text-[13px]"
      >
        사용자(명)
      </text>

      {yTicks.map((tick) => (
        <g key={tick}>
          <line
            x1={PADDING.left}
            x2={WIDTH - PADDING.right}
            y1={y(tick)}
            y2={y(tick)}
            stroke={tick === 0 ? "#374151" : "#d1d5db"}
            strokeWidth={1}
          />
          <text
            x={PADDING.left - 12}
            y={y(tick)}
            textAnchor="end"
            dominantBaseline="middle"
            className="fill-gray-400 text-[13px]"
          >
            {tick}
          </text>
        </g>
      ))}

      {dates.map((date, index) => (
        <text
          key={date}
          x={x(index)}
          y={HEIGHT - PADDING.bottom + 24}
          textAnchor="middle"
          className="fill-gray-400 text-[13px]"
        >
          {format(parseISO(date), "M/d")}
        </text>
      ))}

      {interests.map((item, seriesIndex) => {
        const color = TREND_COLORS[seriesIndex % TREND_COLORS.length];
        return (
          <g key={item.interestId}>
            {item.points.slice(1).map((point, i) => {
              const prev = item.points[i];
              const dashed = prev.estimated || point.estimated;
              return (
                <line
                  key={point.date}
                  x1={x(i)}
                  y1={y(prev.subscriberCount)}
                  x2={x(i + 1)}
                  y2={y(point.subscriberCount)}
                  stroke={color}
                  strokeWidth={3}
                  strokeLinecap="round"
                  strokeDasharray={dashed ? "6 6" : undefined}
                />
              );
            })}
            {item.points.map((point, i) => (
              <circle
                key={point.date}
                cx={x(i)}
                cy={y(point.subscriberCount)}
                r={5}
                fill={point.estimated ? "#ffffff" : color}
                stroke={color}
                strokeWidth={2}
              >
                <title>
                  {`${item.name} ${format(parseISO(point.date), "M/d")}: ${point.subscriberCount}명${
                    point.estimated ? " (추정)" : ""
                  }`}
                </title>
              </circle>
            ))}
          </g>
        );
      })}
    </svg>
  );
}
