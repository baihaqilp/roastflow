import { nextActions } from './nextActions';

const WASHED = ['DEPULPING', 'SORTING', 'WASHING', 'SOAKING'] as const;

describe('nextActions', () => {
  it('offers start and cancel for a planned batch', () => {
    expect(nextActions('PLANNED', [], [...WASHED])).toEqual([{ kind: 'start' }, { kind: 'cancel' }]);
  });

  it('offers the next step of the method in order while processing', () => {
    expect(nextActions('PROCESSING', ['DEPULPING'], [...WASHED])[0]).toEqual({ kind: 'recordStep', stepType: 'SORTING' });
  });

  it('offers drying only after every step of the method is recorded', () => {
    expect(nextActions('PROCESSING', [...WASHED], [...WASHED])).toEqual([{ kind: 'startDrying' }, { kind: 'cancel' }]);
  });

  it('does not allow cancel once drying started', () => {
    expect(nextActions('DRYING', [...WASHED], [...WASHED])).toEqual([{ kind: 'complete' }]);
  });

  it('offers nothing for finished batches', () => {
    expect(nextActions('COMPLETED', [], [])).toEqual([]);
    expect(nextActions('CANCELED', [], [])).toEqual([]);
  });
});
