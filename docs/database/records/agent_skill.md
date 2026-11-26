# `agent_skill` 数据记录

快照日期：2026-11-26。密钥已替换为占位值，其余字段完整保留。生成列参与记录展示，不参与 INSERT。

## 字段

| 字段 | 类型 | 可空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `agent_id` | bigint unsigned | NO | null | 关联 Agent ID |
| `skill_id` | bigint unsigned | NO | null | 关联 Skill ID |
| `sort_order` | int | NO | 0 | Skill 排序值 |
| `enabled` | tinyint(1) | NO | 1 | 关联启用标志，1 启用，0 停用 |

## 全部记录（1 条）

````json
[ {
  "agent_id" : 2,
  "skill_id" : 2,
  "sort_order" : 0,
  "enabled" : 1
} ]
````
