# Data used
| Set | Use | Licence | Source |
|---|---|---|---|
| BRACOL (coffee leaves, studio) | train / validation / test, split by leaf | CC BY 4.0 | data.mendeley.com/datasets/yy2k5y8mxg |
| JMuBEN and JMuBEN2 (coffee close-ups, Kenya) | training only | CC BY 4.0 | data.mendeley.com/datasets/t2r6rszp5c and /tgv3zb82nd |
| RoCoLe (robusta coffee, field photos) | split by plant: 60% train, 10% validation, 30% test | CC BY 4.0 | data.mendeley.com/datasets/c5yvn32dzg |
| iBean (common bean, field, Uganda) | publisher's train / validation / test | MIT | huggingface.co/datasets/AI-Lab-Makerere/beans |
| PlantDoc (other crops) | "other" class; six crops held back to test refusal | CC BY 4.0 | github.com/pratikkayal/PlantDoc-Dataset |

## Things we found while checking the data
- **JMuBEN is mostly copies.** Its 58,000 files are numbered series; the whole leaf-miner set is one series
  and neighbouring files look almost identical. A random split would test the model on copies of its
  training photos, so it is used for training only (400 files per class).
- **The published BRACOL archive is damaged part-way.** 1,402 leaf photos can be read.
- **None of the data was collected in Ethiopia.**
