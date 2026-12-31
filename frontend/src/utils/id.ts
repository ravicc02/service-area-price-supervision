/** 幂等请求号：报送/巡检/工单动作以 requestId 去重（见 docs/CONTRACT.md）。 */
export const requestId = () =>
  (crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`)
